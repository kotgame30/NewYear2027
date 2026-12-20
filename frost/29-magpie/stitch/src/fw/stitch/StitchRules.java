package fw.stitch;

/** Pure server decisions. A proposal has no effect on a thread until HP actually falls. */
final class StitchRules {
    static final int WINDOW = 80;
    static final float BONUS = 3.0f;
    static final float FULL = 0.99f;
    enum Action { MARK, CUT, PLAIN, SHIELD, REJECT }

    // Minecraft yaw is zero at +Z, positive towards -X. Use the victim's body, not its head.
    static double bearing(float bodyYaw, double dx, double dz) {
        if (dx * dx + dz * dz < 1e-8) return Double.NaN;
        return Math.IEEEremainder(Math.toDegrees(Math.atan2(-dx, dz)) - bodyYaw, 360);
    }

    static Action propose(float charge, double angle, boolean marked, boolean own,
                          boolean blocking, boolean hurtCooldown, float incoming) {
        if (blocking) return Action.SHIELD;
        if (!(incoming > 0)) return Action.REJECT;
        if (!(charge >= FULL)) return Action.PLAIN;
        if (!marked) return Action.MARK;
        // Never let +3 make an otherwise rejected hit punch through the vanilla hurt cooldown.
        double side = Math.abs(angle);
        return own && !hurtCooldown && side >= 55 - 1e-8 && side <= 125 + 1e-8
                ? Action.CUT : Action.PLAIN;
    }

    static Action confirm(Action proposal, float hpBefore, float hpAfter, float damage, float blocked) {
        if (blocked > 0 || proposal == Action.SHIELD) return Action.SHIELD;
        if (!(damage > 0 && hpAfter < hpBefore)) return Action.REJECT;
        // A killing cut is still a cut. A dead target never receives a new thread.
        return proposal == Action.MARK && hpAfter <= 0 ? Action.PLAIN : proposal;
    }

    private StitchRules() {}
}
