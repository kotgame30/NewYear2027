"""Test a one-class proposed XP correction in a new private QA copy."""
import difflib
from guard import SOURCE, edit_single

PATH = SOURCE.with_name('SkillEffects.java')
BEFORE = '''    private static void xp(LivingExperienceDropEvent e){
        if(!(e.getAttackingPlayer() instanceof ServerPlayer p)||!(e.getEntity() instanceof Mob mob)
            ||mob.getPersistentData().getBoolean(SPAWNER)||mob.getLastDamageSource()==null
            ||mob.getLastDamageSource().getEntity()!=p||e.getDroppedExperience()<=0)return;'''
AFTER = '''    // During die(), lastDamageSource still describes the preceding hit.
    // Keep only the UUID, never a reference back to the entity, player or world.
    private static final WeakHashMap<Mob,java.util.UUID> FINISHERS=new WeakHashMap<>();
    private static void lethal(LivingDeathEvent e){
        if(!(e.getEntity() instanceof Mob mob)||mob.level().isClientSide)return;
        FINISHERS.remove(mob);
        if(e.getSource().getEntity() instanceof ServerPlayer p
            &&!mob.getPersistentData().getBoolean(SPAWNER)&&bonus(p,Skill.XP)>0)
            FINISHERS.put(mob,p.getUUID());
    }
    private static void xp(LivingExperienceDropEvent e){
        if(!(e.getEntity() instanceof Mob mob)||mob.level().isClientSide)return;
        var finisher=FINISHERS.remove(mob);
        if(!(e.getAttackingPlayer() instanceof ServerPlayer p)
            ||mob.getPersistentData().getBoolean(SPAWNER)||e.getDroppedExperience()<=0)return;
        if(mob.isDeadOrDying()){
            if(!p.getUUID().equals(finisher))return;
        }else if(mob.getLastDamageSource()==null||mob.getLastDamageSource().getEntity()!=p)return;'''
HOOK = '        bus.addListener(SkillEffects::xp);'


def transform(text):
    if text.count(BEFORE) != 1 or text.count(HOOK) != 1:
        raise ValueError('Unexpected skill implementation')
    return text.replace(BEFORE, AFTER).replace(HOOK,
        '        bus.addListener(EventPriority.LOWEST,SkillEffects::lethal);\n'+HOOK)


def patch():
    name = PATH.relative_to(PATH.parents[4]).as_posix()
    text = PATH.read_text('utf8')
    lines = difflib.unified_diff(text.splitlines(True),transform(text).splitlines(True),
                                 'a/'+name,'b/'+name,n=2)
    return 'diff --git a/'+name+' b/'+name+'\n'+''.join(lines)


def build(root, libraries, client):
    edit_single(root, libraries, client, PATH, transform, 'before-xp.jar')
