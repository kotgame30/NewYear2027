package fw.stitch;

import static fw.stitch.StitchRules.*;
import static fw.stitch.StitchRules.Action.*;

/** Run with only javac/java (no game or test library). Both the client and the world stay untouched. */
public final class StitchRulesTest {
    private static int checked;
    private static void check(boolean value, String test) {
        if (!value) throw new AssertionError(test);
        checked++;
    }

    private static double approach(float yaw, double offset) {
        double radians = Math.toRadians(yaw + offset);
        return bearing(yaw, -2 * Math.sin(radians), 2 * Math.cos(radians));
    }

    public static void main(String[] args) {
        check(WINDOW == 80 && BONUS == 3 && FULL == .99f, "prototype numbers");
        check(bearing(0, 0, 3) == 0, "south-facing front");
        check(bearing(0, -3, 0) == 90 && bearing(0, 3, 0) == -90, "signed side");
        check(propose(1, bearing(0,0,0), true,true,false,false,6) == PLAIN, "overlap has no side");
        for (float body : new float[]{0, 67, -90, 180, 303, 735, -733}) {
            for (int direction : new int[]{-1, 1}) {
                for (double offset : new double[]{0, 54.999, 55, 62, 90, 125, 125.001, 180}) {
                    boolean side = offset >= 55 && offset <= 125;
                    double angle = approach(body, direction * offset);
                    check(Math.abs(Math.abs(angle) - offset) < 1e-6, "rotation");
                    check(propose(1,angle,false,false,false,false,6) == MARK, "first strike");
                    check(propose(.99f,angle,true,true,false,false,6) == (side ? CUT : PLAIN), "sector");
                    check(propose(.989f,angle,true,true,false,false,6) == PLAIN, "undercharged cut");
                    check(propose(.989f,angle,false,false,false,false,6) == PLAIN, "undercharged mark");
                    check(propose(1,angle,true,false,false,false,6) == PLAIN, "no stealing or refreshing");
                    check(propose(1,angle,true,true,true,false,6) == SHIELD, "shielded cut");
                    check(propose(1,angle,false,false,true,false,6) == SHIELD, "shielded mark");
                    check(propose(1,angle,true,true,false,true,6) == PLAIN, "no cooldown bypass");
                    check(propose(1,angle,true,true,false,false,0) == REJECT, "no damage to amplify");
                }
            }
        }
        for (Action proposal : new Action[]{MARK, CUT}) {
            check(confirm(proposal,20,20,0,0) == REJECT, "absorbed");
            check(confirm(proposal,20,20,3,0) == REJECT, "health unchanged");
            check(confirm(proposal,20,17,0,0) == REJECT, "unconfirmed");
            check(confirm(proposal,20,17,3,2) == SHIELD, "partial shield");
            check(confirm(proposal,20,17,3,0) == proposal, "normal mitigated hit");
        }
        check(confirm(MARK,2,0,6,0) == PLAIN, "no thread on a corpse");
        check(confirm(CUT,2,0,9,0) == CUT, "lethal cut");
        System.out.println("PASS StitchRules checks=" + checked);
    }
}
