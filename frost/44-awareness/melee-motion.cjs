// Original Player Animator clips for the northern claymore.
// Both hands point at the same moving grip. Torso turn takes the wrists through
// the arc, the tip lags at the wind-up and follows the weight through contact.
// Time in animation ticks (0..24), angles authored here in degrees.
const fs=require('node:fs'),path=require('node:path');
const dir=path.join(__dirname,'res/assets/frosteye/player_animations');
fs.mkdirSync(dir,{recursive:true});
const rad=x=>Math.round(x*Math.PI/180*10000)/10000;
function write(name,beats){
 const moves=beats.map(([tick,turn,lean,pitch,reach,blade,drift,roll,step,easing])=>{
  const arm=(s)=>({pitch:rad(pitch+s*2.7),yaw:rad((s===1?-24:24)+reach),roll:rad(-s*2.5)});
  return {tick,easing:easing||'EASEINOUTSINE',turn:0,
   torso:{pitch:rad(lean),yaw:rad(turn),roll:rad(roll)},
   head:{yaw:rad(-turn*.69),roll:rad(-roll*.7)},
   rightArm:arm(1),leftArm:name==='north_vault_one'?{
    pitch:rad(-41-.63*(pitch+60)),yaw:rad(-8-turn*.4),roll:rad(-24+roll)
   }:arm(-1),
   rightItem:{pitch:rad(blade),yaw:rad(24+drift),roll:rad(roll*.42)},
   rightLeg:{pitch:rad(-step),yaw:rad(14-turn*.61),roll:rad(-6)},
   leftLeg:{pitch:rad(step),yaw:rad(-12-turn*.61),roll:rad(6)}};
 });
 save(name,moves);
}
function save(name,moves){
 const clip={name,author:'FROST WAR',emote:{isLoop:false,returnTick:0,beginTick:3,endTick:24,stopTick:30,degrees:false,moves}};
 fs.writeFileSync(path.join(dir,name+'.json'),JSON.stringify(clip,null,1)+'\n');
}
for(const s of [-1,1]){
 const beats=[
  [2,14,2,-51,3,7,0,0,-2],
  [5,48,-3,-69,9,20,19,4,-7],
  [8,66,-7,-82,10,7,28,5,-11,'EASEINQUAD'],
  [10,33,-3,-77,6,-3,14,3,-4,'LINEAR'],
  [11,-2,3,-72,0,-8,0,0,5,'LINEAR'],
  [12,-42,6,-67,-7,-5,-11,-4,12,'EASEOUTSINE'],
  [15,-68,12,-54,-9,4,-15,-7,14],
  [18,-58,9,-51,-7,8,-17,-5,9],
  [21,-27,4,-50,-2,10,-7,-1,5],
  [24,-6,1,-48,0,8,0,0,0]
 ];
 for(const b of beats){
  for(const axis of [1,4,6,7,8])b[axis]*=-s;
  b[5]=-.65*b[5]-57;
  if(b[0]>=8&&b[0]<=15)b[0]+=1;
 }
 write('north_cut_'+(s>0?'right':'left'),beats);
}
write('north_slam',[
 [2,-17,4,-56,-6,5,-6,3,-4],
 [5,6,-1,-104,2,14,8,-4,-9],
 [8,17,-12,-151,3,24,7,-4,-13,'EASEINQUAD'],
 [10,11,-4,-109,2,4,3,-3,-4,'LINEAR'],
 [11,3,5,-76,0,-46,1,-1,7,'LINEAR'],
 [12,-4,14,-53,0,-49,-1,0,12,'EASEOUTSINE'],
 [14,-11,21,-40,-1,-43,-3,3,16],
 [17,-8,15,-42,-1,-39,-4,2,11],
 [20,-5,8,-46,0,-8,-2,0,7],
 [24,1,1,-50,0,6,0,0,2]
]);

// Vault. The actual jump comes from collision-aware movement. Keep the centre
// of mass over the feet and bring the point down in the landing tick, not later.
const vault=[
 [2,0,9,-53,0,-12,-4,1,-1],
 [4,16,-4,-93,4,0,8,-4,-4],
 [6,27,-10,-134,6,9,13,-8,-6],
 [8,22,-12,-155,5,21,12,-6,-8,'EASEINQUAD'],
 [10,9,-4,-117,2,-13,4,-3,0,'LINEAR'],
 [11,3,7,-82,0,-50,0,-1,6,'LINEAR'],
 [12,-6,16,-59,-2,-55,-3,1,10,'EASEOUTSINE'],
 [14,-11,19,-47,-3,-56,-6,3,11],
 [16,-12,14,-49,-4,-46,-6,3,10],
 [19,-6,8,-55,-3,-27,-4,2,7],
 [22,-2,2,-58,-1,-9,-2,1,3],
 [24,0,0,-55,0,5,0,0,0]
];
write('north_vault',vault);
write('north_vault_one',vault.map(([t,y,h,x,j,z,d,v,s,e])=>[t,y*1.42,h*.78,x*.94,j+5,z+5,d-8,v*1.32,s,e]));

// One-handed techniques. The left arm is free unless specified, preserving
// torch, shield and the transition to the opposing hand during the duet.
// Values: tick / pelvis turn / pitch / arm pitch / adduction / wrist pitch /
// point lead / bank / stepping leg / ease. Keep translation out of the clips.
function solo(name,keys){
 const moves=keys.map(([tick,yaw,lean,pitch,reach,blade,drift,roll,step,easing])=>({
  tick,easing:easing||'EASEINOUTSINE',turn:0,
  torso:{pitch:rad(lean),yaw:rad(yaw),roll:rad(roll)},
  head:{yaw:rad(-yaw*.71),roll:rad(-roll*.65)},
  rightArm:{pitch:rad(pitch),yaw:rad(reach),roll:rad(roll*.62)},
  rightItem:{pitch:rad(blade),yaw:rad(drift-reach*.45),roll:rad(-roll*.52)},
  rightLeg:{pitch:rad(-step),yaw:rad(7-yaw*.62),roll:rad(-4)},
  leftLeg:{pitch:rad(step),yaw:rad(-5-yaw*.62),roll:rad(4)}
 }));
 save(name,moves);
}
// A compact draw, a straight extension with the leading shoulder, then
// a quick recoil. The hilt has to stay below the reticle even in first person.
const thrust=[
 [2,0,1,-37,-3,-5,2,0,0],
 [5,17,3,-42,6,-18,-6,3,-5],
 [8,33,5,-25,14,-28,-22,5,-10,'EASEINSINE'],
 [10,23,4,-47,7,-46,-14,3,-6,'EASEINQUAD'],
 [11,3,2,-70,-8,-57,-1,1,6,'LINEAR'],
 [12,-13,4,-86,-8,-63,3,-2,14,'EASEOUTSINE'],
 [13,-16,6,-88,-6,-64,5,-3,15],
 [15,-10,5,-75,-7,-57,2,-2,11],
 [18,6,3,-52,-2,-37,-4,2,5],
 [21,8,2,-42,0,-12,-6,2,1],
 [24,0,0,-38,-2,0,0,0,0]
];
solo('point_stab',thrust);
write('pole_stab',thrust.map(([t,y,l,a,r,p,d,b,s,e])=>[t,y*.62,l,a,0,p,d*.5,b*.51,s,e]));
// The riposte comes up from the hip as the shield arm clears the line.
solo('riposte_uppercut_right',[
 [2,6,3,-30,-7,-15,2,-1,0],
 [6,27,9,-14,12,-46,5,7,-9],
 [9,40,12,-8,15,-58,11,8,-11,'EASEINQUAD'],
 [11,16,6,-48,4,-57,-4,5,0,'LINEAR'],
 [12,0,0,-73,-15,-49,-8,0,9,'LINEAR'],
 [14,-24,-7,-116,-25,-33,-8,-7,14,'EASEOUTSINE'],
 [16,-30,-6,-121,-30,-26,-5,-9,12],
 [20,-16,2,-78,-17,-9,-3,-3,6],
 [24,0,1,-42,0,-4,1,0,0]
]);
const sweep=[
 [2,1,1,-34,3,-4,4,0,0],
 [5,21,-4,-57,24,-19,10,5,-7],
 [8,36,-5,-81,36,-46,24,7,-12,'EASEINSINE'],
 [10,28,0,-84,14,-54,19,4,-6,'EASEINQUAD'],
 [11,7,3,-82,-4,-55,3,2,5,'LINEAR'],
 [12,-8,5,-74,-19,-55,-3,-2,11,'LINEAR'],
 [14,-36,10,-61,-41,-49,-12,-5,16,'EASEOUTSINE'],
 [16,-41,9,-49,-49,-42,-12,-4,15],
 [19,-25,5,-39,-34,-32,-6,-1,10],
 [22,-6,1,-36,-13,-14,-2,0,4],
 [24,0,0,-38,-5,-5,0,0,0]
];
solo('duet_slash_horizontal_right',sweep);
solo('flow_swipe_horizontal_right',sweep.map(([t,y,l,a,r,p,d,b,s,e])=>[t,y*.78,l*.5,a*.96,r*.86,p,d*.7,b*.4,s*.7,e]));
solo('duet_return',[
 [2,23,5,-28,20,-28,11,6,-4],
 [5,34,8,-36,26,-52,14,9,-8],
 [8,29,6,-46,21,-55,13,6,-5,'EASEINQUAD'],
 [10,13,3,-61,1,-63,6,4,2,'LINEAR'],
 [11,1,0,-76,-13,-57,-1,0,7,'LINEAR'],
 [12,-13,-4,-88,-23,-48,-8,-3,13,'LINEAR'],
 [14,-31,-6,-108,-37,-38,-10,-7,16,'EASEOUTSINE'],
 [16,-34,-5,-112,-38,-29,-10,-8,14],
 [19,-19,0,-73,-23,-24,-4,-4,7],
 [24,0,1,-42,-5,-5,1,0,0]
]);
// The frost front blooms from the lateral cut. Heavy weapons use the same
// release time with a smaller shoulder roll to keep both palms at the grip.
const rime=sweep.map(([t,y,l,a,r,p,d,b,s,e])=>[t,y*.86,l,a-(t>=5&&t<=10?13:0),r,p,d,b*1.14,s,e]);
solo('winter_edge',rime);
write('winter_pole',rime.map(([t,y,l,a,r,p,d,b,s,e])=>[t,y*1.53,l,a,r*.18,p,d,b*.75,s,e]));
// Cross. The wrists pass at different heights and times, so the two edges
// do not occupy the same plane. First contact on tick 9, second on tick 11.
const scissor=[
 // tick, yaw, lean, bank, main pitch,yaw,wrist, off pitch,yaw,wrist, step
 [2,0,2,0, -39,7,-5, -37,-7,-6, 0],
 [5,7,1,2, -79,34,-26, -76,-26,-29, -5],
 [8,17,-6,4, -119,48,-42, -106,-44,-46, -10,'EASEINSINE'],
 [10,12,-4,3, -107,32,-49, -112,-45,-44, -7,'EASEINQUAD'],
 [11,2,1,2, -90,4,-55, -101,-35,-48, 3,'LINEAR'],
 [12,-10,4,-1, -70,-23,-58, -95,-25,-55, 10,'LINEAR'],
 [13,-15,7,-4, -54,-39,-55, -89,-7,-55, 13,'LINEAR'],
 [14,-3,9,-1, -43,-48,-48, -75,18,-57, 14,'LINEAR'],
 [15,11,10,4, -38,-51,-43, -58,43,-55, 12,'EASEOUTSINE'],
 [17,20,11,5, -31,-48,-35, -49,57,-47, 11],
 [20,10,6,2, -39,-18,-17, -55,26,-21, 6],
 [24,0,1,0, -39,3,-4, -42,-3,-6, 1]
];
save('split_cross',scissor.map(([tick,yaw,bend,bank,a,b,w,l,m,z,s,easing])=>({
 tick,easing:easing||'EASEINOUTSINE',turn:0,
 torso:{pitch:rad(bend),yaw:rad(yaw),roll:rad(bank)},
 head:{yaw:rad(-yaw*.65),roll:rad(-bank*.75)},
 rightArm:{pitch:rad(a),yaw:rad(b),roll:rad(5)},leftArm:{pitch:rad(l),yaw:rad(m),roll:rad(-6)},
 rightItem:{pitch:rad(w),yaw:rad(-b*.24),roll:rad(-6)},leftItem:{pitch:rad(z),yaw:rad(-m*.17),roll:rad(5)},
 rightLeg:{pitch:rad(-s),yaw:rad(-yaw*.8),roll:rad(-8)},leftLeg:{pitch:rad(s),yaw:rad(-yaw*.8),roll:rad(8)}
})));
