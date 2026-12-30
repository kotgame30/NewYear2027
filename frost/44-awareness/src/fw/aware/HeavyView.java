package fw.aware;

import net.bettercombat.api.AttackHand;

/** The final overhead beat is narrow and must never be shown as an area attack. */
final class HeavyView {
 private HeavyView(){}
 static int accent(AttackHand hand){
  if(!Heavy.blade(hand))return 9;
  return Heavy.wide(hand)?17:18;
 }
}
