package northatlas;

import java.util.Arrays;

/** Shared deterministic prerequisite closure. Works on an immutable snapshot, no inventory mutation. */
public final class SeasonPlan {
    public static final int ALL=999,SCHOOL=300;
    public static final int[] BRANCHES={0,1,2,3,11,4,6,7};
    public static final String[] NAMES={"Выживание","Ближний бой","Огнестрел","Магия","Скрытность","","Алхимия","Оборона","","","","Лучник"};
    public static final String[] SCHOOLS={"Мороз","Руны","Духи","Пламя","Тьма","Лечение"};
    public record Reset(int target,int[] before,int[] after,int refund,int nodes,int ranks,int dependent,int bindings){}
    private SeasonPlan(){}
    public static int ordinary(int[] ranks){
        int sum=0;
        for(int i=0;i<Math.min(SeasonRates.SIZE,ranks.length);i++){
            var row=SeasonRates.get(i);
            if(row!=null&&row.group()<140)sum+=row.value(ranks[i]);
        }
        return sum;
    }
    public static int count(int[] ranks,boolean legendary){
        int sum=0;
        for(int i=140;i<Math.min(SeasonRates.SIZE,ranks.length);i++){
            var row=SeasonRates.get(i);
            if(row!=null&&row.group()==i&&ranks[i]>0&&(!legendary||row.gate()==30))sum++;
        }
        return sum;
    }
    public static int blocked(int[] skills,int i){
        var r=SeasonRates.get(i);if(r==null||r.group()<140)return 0;
        int root=r.group();
        if(root>=skills.length)return 4;
        if(skills[root]<1){
            if(i!=root)return 4;
            if(r.gate()==30&&count(skills,true)>0)return 3;
            if(count(skills,false)>=2)return 2;
        }
        return ordinary(skills)<r.gate()?1:0;
    }
    public static int price(int[] ranks){int v=0;for(int i=0;i<ranks.length;i++)v+=SeasonRates.value(i,ranks[i]);return v;}
    public static int total(int group){
        int sum=0;
        for(int i=0;i<SeasonRates.SIZE;i++){
            var row=SeasonRates.get(i);
            if(row!=null&&match(row,group))sum+=row.value(row.prices().length);
        }
        return sum;
    }
    public static boolean valid(int group){
        if(group==ALL||group>=SCHOOL&&group<SCHOOL+6)return true;
        for(int b:BRANCHES)if(b==group)return true;
        var r=SeasonRates.get(group);return r!=null&&group>=140&&r.group()==group;
    }
    public static String title(int group){
        if(group==ALL)return "Все навыки";
        if(group>=SCHOOL&&group<SCHOOL+6)return SCHOOLS[group-SCHOOL];
        if(group>=140&&SeasonRates.get(group)!=null)return SeasonRates.get(group).name();
        return group>=0&&group<NAMES.length?NAMES[group]:"";
    }
    public static boolean match(SeasonRates.Row row,int id){
        return id==ALL||row.group()==id||row.group()==3&&id==SCHOOL+row.school();
    }
    public static int invested(int[] ranks,int target){
        int v=0;
        for(int i=0;i<Math.min(ranks.length,SeasonRates.SIZE);i++){
            var r=SeasonRates.get(i);if(r!=null&&match(r,target))v+=r.value(ranks[i]);
        }
        return v;
    }
    public static Reset plan(int[] source,int target,int[] slots){
        if(!valid(target))return null;
        int[] before=Arrays.copyOf(source,SeasonRates.SIZE),after=before.clone();
        int direct=0,dependent=0,changed=0,total=0;
        for(int i=0;i<after.length;i++){
            var row=SeasonRates.get(i);
            if(after[i]>0&&row!=null&&match(row,target)){after[i]=0;direct++;}
        }
        if(direct==0)return null;
        // Only remove ranks. Preserve valid alternative paths and any independent first rank.
        boolean again;
        do{
            again=false;int core=ordinary(after);
            for(int i=0;i<after.length;i++){
                var r=SeasonRates.get(i);if(after[i]<=0||r==null)continue;
                int next=after[i];
                if(r.group()>=140&&(core<r.gate()||after[r.group()]<1))next=0;
                while(next>0&&!r.allowed(after,next))next--;
                if(next!=after[i]){after[i]=next;again=true;}
            }
        }while(again);
        for(int i=0;i<after.length;i++)if(after[i]!=before[i]){
            changed++;total+=before[i]-after[i];
            if(!match(SeasonRates.get(i),target))dependent++;
        }
        int unbound=0;
        if(slots!=null)for(int id:slots)if(id>=0&&id<before.length&&before[id]>0&&after[id]==0)unbound++;
        return new Reset(target,before,after,price(before)-price(after),changed,total,dependent,unbound);
    }
}
