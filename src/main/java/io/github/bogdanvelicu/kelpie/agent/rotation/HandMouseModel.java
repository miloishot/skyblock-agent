package io.github.bogdanvelicu.kelpie.agent.rotation;

import java.util.SplittableRandom;

/**
 * A pure, per-session model of a hand on a mouse producing camera turns. It turns a target yaw/pitch into a
 * continuous desired angle plus whole mouse-count deltas. It never touches Minecraft: the caller supplies current
 * and target angles, elapsed frame time, sensitivity and whether the move is critical/precise.
 *
 * <p>Natural mode: Fitts-like stroke duration, minimum-jerk slow-in/slow-out, a small perpendicular bow and bounded
 * tremor, reaction latency for new targets, usually a slight overshoot with corrective strokes, short lift pauses
 * for turns wider than the hand's threshold, pitch moves slower/looser, and bounded idle drift. Precise mode:
 * immediate, monotonic, never overshoots and emits only counts that stay on the near side of the target.
 *
 * <p>Mouse counts are quantised using the vanilla sensitivity formula. In natural mode the fractional remainder is
 * carried between frames, so small moves eventually make progress instead of being rounded to zero forever.
 * Callers should apply the returned {@code mouseYaw}/{@code mousePitch} counts (or use the continuous desired angles
 * for visual interpolation); the model feeds back on the actual current angles on the next call.
 */
public final class HandMouseModel {
    /** Endpoint tolerance for natural strokes, in degrees. */
    public static final float NATURAL_SETTLE_DEGREES = 0.35f;
    /** A target shift larger than this mid-gesture retargets the hand from its current angle without restarting latency. */
    public static final float RETARGET_EPSILON_DEGREES = 0.5f;

    private static final int MAX_CORRECTIONS = 4;
    private static final double MS = 1000.0;

    private final HandProfile profile;
    private final SplittableRandom rng;
    private final double idlePhaseYaw1;
    private final double idlePhaseYaw2;
    private final double idlePhasePitch;
    private final double tremorPhase;

    private double clockMs;
    private double residualYawCounts;
    private double residualPitchCounts;
    private boolean hasTarget;
    private float lastTargetYaw;
    private float lastTargetPitch;

    private Stroke stroke;
    private double reactionRemainingMs;
    private double liftRemainingMs;
    private boolean skipReaction;
    private boolean nextIsCorrection;
    private int corrections;

    public HandMouseModel(long sessionSeed) {
        this(HandProfile.forSeed(sessionSeed));
    }

    public HandMouseModel(HandProfile profile) {
        this.profile = profile;
        this.rng = new SplittableRandom(profile.seed() ^ 0x2545F4914F6CDD1DL);
        this.idlePhaseYaw1 = rng.nextDouble() * Math.PI * 2.0;
        this.idlePhaseYaw2 = rng.nextDouble() * Math.PI * 2.0;
        this.idlePhasePitch = rng.nextDouble() * Math.PI * 2.0;
        this.tremorPhase = rng.nextDouble() * Math.PI * 2.0;
    }

    public HandProfile profile() {
        return profile;
    }

    /** One frame's camera result. Angles are degrees; mouse counts are whole counts from the input current angles. */
    public record Step(float desiredYaw, float desiredPitch, float deltaYaw, float deltaPitch, int mouseYaw,
                       int mousePitch, boolean moving, boolean lifting, boolean reacting, boolean precise) {
    }

    /**
     * Advance the hand by {@code dtSeconds}.
     *
     * @param currentYaw      player's actual current yaw
     * @param currentPitch    player's actual current pitch
     * @param targetYaw       desired yaw (wrapped internally)
     * @param targetPitch     desired pitch (clamped internally to [-90,90])
     * @param dtSeconds       frame time, finite and > 0 (also accepts tiny or large frames)
     * @param sensitivity     Minecraft mouse sensitivity slider 0..1
     * @param precise         true for critical aim: immediate, monotonic, no overshoot/bow/tremor/drift
     */
    public Step step(float currentYaw, float currentPitch, float targetYaw, float targetPitch, float dtSeconds,
                     float sensitivity, boolean precise) {
        return step(currentYaw, currentPitch, targetYaw, targetPitch, dtSeconds, sensitivity, precise,
                Float.POSITIVE_INFINITY);
    }

    /**
     * Same as {@link #step(float, float, float, float, float, float, boolean)}, with an optional steering bound in
     * degrees per 50ms game tick. A finite bound lengthens strokes (and hard-clamps peak output) so a HAND request's
     * configured speed remains a ceiling. Pass {@link Float#POSITIVE_INFINITY} for unconstrained hand timing.
     */
    public Step step(float currentYaw, float currentPitch, float targetYaw, float targetPitch, float dtSeconds,
                     float sensitivity, boolean precise, float maxDegreesPerTick) {
        if (!(dtSeconds > 0f) || !Float.isFinite(dtSeconds)) {
            throw new IllegalArgumentException("dtSeconds must be finite and > 0");
        }
        if (!(sensitivity >= 0f && sensitivity <= 1f)) {
            throw new IllegalArgumentException("sensitivity must be in [0,1]");
        }
        if (!(maxDegreesPerTick > 0f) || Float.isNaN(maxDegreesPerTick)) {
            throw new IllegalArgumentException("maxDegreesPerTick must be > 0 (or +Infinity)");
        }
        float curYaw = HandMath.wrapDegrees(currentYaw);
        float curPitch = HandMath.clampPitch(currentPitch);
        float tgtYaw = HandMath.wrapDegrees(targetYaw);
        float tgtPitch = HandMath.clampPitch(targetPitch);
        double dtMs = dtSeconds * MS;
        double degPerCount = HandMath.degreesPerCount(sensitivity);
        clockMs += dtMs;

        if (hasTarget) {
            float shift = HandMath.angleDistance(lastTargetYaw, lastTargetPitch, tgtYaw, tgtPitch);
            if (shift > RETARGET_EPSILON_DEGREES) {
                boolean wasMoving = stroke != null;
                boolean wasLifting = liftRemainingMs > 0;
                boolean wasReacting = reactionRemainingMs > 0;
                if (wasMoving || wasLifting) {
                    // A look-ahead target changed while the hand was moving/lifted: re-aim from the current angle at once.
                    stroke = null;
                    liftRemainingMs = 0;
                    skipReaction = true;
                    nextIsCorrection = false;
                    corrections = 0;
                }
                if (wasReacting) {
                    // Still waiting to react: start the reaction clock over for the new target, rather than teleporting.
                    reactionRemainingMs = 0;
                    skipReaction = false;
                }
                if (!wasMoving && !wasLifting && !wasReacting) {
                    skipReaction = false;
                }
            }
        }
        hasTarget = true;
        lastTargetYaw = tgtYaw;
        lastTargetPitch = tgtPitch;

        if (precise) {
            if (stroke != null && !stroke.precise) {
                stroke = null;
            }
            reactionRemainingMs = 0;
            liftRemainingMs = 0;
            corrections = 0;
            nextIsCorrection = false;
            residualYawCounts = 0;
            residualPitchCounts = 0;
            if (stroke == null) {
                skipReaction = true;
            }
        } else if (stroke != null && stroke.precise) {
            stroke = null;
        }

        // Precise mode truncates each axis toward zero, so both axes can each be just under one count away.
        float tolerance = precise ? Math.max(0.14f, (float) (degPerCount * Math.sqrt(2.0)))
                : NATURAL_SETTLE_DEGREES;
        float errYaw = HandMath.yawDelta(curYaw, tgtYaw);
        float errPitch = tgtPitch - curPitch;
        float err = (float) Math.hypot(errYaw, errPitch);

        float desiredYaw = curYaw;
        float desiredPitch = curPitch;
        boolean moving = false;
        boolean lifting = false;
        boolean reacting = false;

        if (stroke == null) {
            if (liftRemainingMs > 0) {
                liftRemainingMs = Math.max(0, liftRemainingMs - dtMs);
                lifting = true;
                // The hand is lifted: no motion this frame. Next frame starts the next stroke (skipReaction is set).
            } else if (reactionRemainingMs > 0) {
                reactionRemainingMs = Math.max(0, reactionRemainingMs - dtMs);
                reacting = true;
                if (reactionRemainingMs <= 0) {
                    // Reaction elapsed: start moving on the next frame rather than sampling another latency.
                    skipReaction = true;
                }
            } else if (err <= tolerance && !nextIsCorrection) {
                // Settled: bounded idle wander around the aim point (never in precise mode).
                if (!precise && profile.driftAmplitudeDeg() > 0) {
                    double a = profile.driftAmplitudeDeg();
                    double t = clockMs;
                    double dy = a * (0.70 * Math.sin(t * 0.0027 + idlePhaseYaw1)
                            + 0.30 * Math.sin(t * 0.0061 + idlePhaseYaw2));
                    double dp = a * 0.55 * Math.sin(t * 0.0033 + idlePhasePitch);
                    desiredYaw = HandMath.wrapDegrees(tgtYaw + (float) dy);
                    desiredPitch = HandMath.clampPitch(tgtPitch + (float) dp);
                }
            } else {
                if (!skipReaction && !precise) {
                    reactionRemainingMs = sampleReactionMs(err);
                    if (reactionRemainingMs > 0) {
                        reacting = true;
                    }
                }
                if (reactionRemainingMs <= 0) {
                    startStroke(curYaw, curPitch, tgtYaw, tgtPitch, precise, nextIsCorrection, maxDegreesPerTick);
                    skipReaction = false;
                    nextIsCorrection = false;
                }
            }
        }

        if (stroke != null) {
            moving = true;
            Stroke s = stroke;
            s.elapsedMs += dtMs;
            double progress = Math.clamp(s.elapsedMs / s.durationMs, 0.0, 1.0);
            double eased = HandMath.minimumJerk(progress);
            double dY = s.endYaw - s.startYaw;
            double dP = s.endPitch - s.startPitch;
            double distance = Math.hypot(dY, dP);
            double ux = distance > 1e-6 ? dY / distance : 0.0;
            double uy = distance > 1e-6 ? dP / distance : 0.0;
            double arc = Math.sin(Math.PI * eased);
            double outYaw = s.startYaw + dY * eased;
            double outPitch = s.startPitch + dP * eased;
            if (!s.precise && distance > 1e-6) {
                outYaw += -uy * s.bowDeg * arc;
                outPitch += ux * s.bowDeg * arc;
                double tremor = (0.018 + profile.driftAmplitudeDeg() * 0.16) * arc
                        * Math.sin(clockMs * 0.031 + tremorPhase);
                outYaw += tremor;
                outPitch += -uy * tremor * 0.5;
            }
            desiredYaw = HandMath.wrapDegrees((float) outYaw);
            desiredPitch = HandMath.clampPitch((float) outPitch);

            if (progress >= 1.0) {
                desiredYaw = HandMath.wrapDegrees((float) s.endYaw);
                desiredPitch = HandMath.clampPitch((float) s.endPitch);
                stroke = null;
                if (!s.finalStroke) {
                    // Wide turn segment done: a short mouse lift before the next segment.
                    liftRemainingMs = 28.0 + rng.nextDouble() * 34.0;
                    skipReaction = true;
                    nextIsCorrection = false;
                } else {
                    float remaining = HandMath.angleDistance(desiredYaw, desiredPitch, tgtYaw, tgtPitch);
                    if (remaining > tolerance && corrections < MAX_CORRECTIONS) {
                        skipReaction = true;
                        nextIsCorrection = true;
                    } else {
                        skipReaction = false;
                        nextIsCorrection = false;
                        corrections = 0;
                    }
                }
            }
        }

        if (Float.isFinite(maxDegreesPerTick)) {
            float rawYaw = HandMath.yawDelta(curYaw, desiredYaw);
            float rawPitch = desiredPitch - curPitch;
            double rawStep = Math.hypot(rawYaw, rawPitch);
            if (rawStep > maxDegreesPerTick) {
                double scale = maxDegreesPerTick / rawStep;
                desiredYaw = HandMath.wrapDegrees(curYaw + (float) (rawYaw * scale));
                desiredPitch = HandMath.clampPitch(curPitch + (float) (rawPitch * scale));
            }
        }

        float deltaYaw = HandMath.yawDelta(curYaw, desiredYaw);
        float deltaPitch = desiredPitch - curPitch;
        int mouseYaw;
        int mousePitch;
        if (precise) {
            mouseYaw = truncateCounts(deltaYaw, degPerCount);
            mousePitch = truncateCounts(deltaPitch, degPerCount);
        } else {
            double rawYaw = deltaYaw / degPerCount + residualYawCounts;
            mouseYaw = (int) Math.round(rawYaw);
            residualYawCounts = rawYaw - mouseYaw;
            double rawPitch = deltaPitch / degPerCount + residualPitchCounts;
            mousePitch = (int) Math.round(rawPitch);
            residualPitchCounts = rawPitch - mousePitch;
        }
        return new Step(desiredYaw, desiredPitch, deltaYaw, deltaPitch, mouseYaw, mousePitch,
                moving, lifting, reacting, precise);
    }

    private int truncateCounts(float deltaDeg, double degPerCount) {
        return (int) Math.signum(deltaDeg) * (int) Math.floor(Math.abs(deltaDeg) / degPerCount + 1e-9);
    }

    private double sampleReactionMs(float errorDegrees) {
        if (profile.reactionMs() <= 0) {
            return 0.0;
        }
        double distanceFactor = 1.0 + Math.min(0.35, Math.abs(errorDegrees) / 180.0 * 0.35);
        return profile.reactionMs() * distanceFactor * (0.84 + rng.nextDouble() * 0.32);
    }

    /**
     * Begin a stroke from the current real angle toward the target. Intermediate wide-turn segments stop at the hand's
     * lift threshold; the final segment of a natural goal may deliberately miss (mostly long, sometimes short) and is
     * followed by correction. Corrections go straight to the target with no intentional miss.
     */
    private void startStroke(float curYaw, float curPitch, float tgtYaw, float tgtPitch, boolean precise,
                             boolean correction, float maxDegreesPerTick) {
        float dYaw = HandMath.yawDelta(curYaw, tgtYaw);
        float dPitch = tgtPitch - curPitch;
        double dist = Math.hypot(dYaw, dPitch);
        if (dist < 1e-5) {
            return;
        }
        if (correction) {
            if (corrections < MAX_CORRECTIONS) {
                corrections++;
            }
        } else {
            corrections = 0;
        }
        double ux = dYaw / dist;
        double uy = dPitch / dist;
        double verticalShare = Math.abs(dPitch) / dist;
        boolean widthSplit = !precise && !correction && dist > profile.liftThresholdDeg();
        double segment = widthSplit ? profile.liftThresholdDeg() : dist;
        double endYaw = curYaw + ux * segment;
        double endPitch = curPitch + uy * segment;
        double bow = 0.0;
        if (!precise && !correction) {
            double magnitude = dist * profile.accuracy() * (0.55 + rng.nextDouble() * 0.45);
            boolean over = rng.nextDouble() < profile.overshootBias();
            double signed = (over ? 1.0 : -0.72) * magnitude;
            endYaw += ux * signed * profile.yawLaxity();
            endPitch += uy * signed * profile.pitchLaxity();
            double bowMax = Math.min(0.55, segment * 0.009);
            bow = (rng.nextBoolean() ? 1.0 : -1.0) * bowMax * (0.55 + rng.nextDouble() * 0.45);
        }
        endPitch = HandMath.clampPitch((float) endPitch);
        double base = HandMath.baseDurationMs(segment);
        double duration = base / profile.tempo();
        duration *= 1.0 + (profile.pitchLaxity() - 1.0) * verticalShare;
        if (precise) {
            duration /= 1.35;
        } else if (correction) {
            duration *= 0.62;
        }
        if (Float.isFinite(maxDegreesPerTick)) {
            // Peak derivative of minimum-jerk is 1.875 at its midpoint; keep that peak under the per-tick ceiling.
            double minimumDurationForCap = 1.875 * segment * 50.0 / maxDegreesPerTick;
            duration = Math.max(duration, minimumDurationForCap);
        }
        double liftThreshold = profile.liftThresholdDeg();
        boolean finalStroke = precise || correction || !widthSplit;
        stroke = new Stroke(curYaw, curPitch, endYaw, endPitch, Math.max(18.0, duration), finalStroke,
                precise, bow);
    }

    /** Endpoint data only; no randomness except values drawn by the enclosing model. */
    private static final class Stroke {
        final float startYaw;
        final float startPitch;
        final double endYaw;
        final double endPitch;
        final double durationMs;
        double elapsedMs;
        final boolean finalStroke;
        final boolean precise;
        final double bowDeg;

        Stroke(float startYaw, float startPitch, double endYaw, double endPitch, double durationMs,
               boolean finalStroke, boolean precise, double bowDeg) {
            this.startYaw = startYaw;
            this.startPitch = startPitch;
            this.endYaw = endYaw;
            this.endPitch = endPitch;
            this.durationMs = durationMs;
            this.finalStroke = finalStroke;
            this.precise = precise;
            this.bowDeg = bowDeg;
        }
    }
}
