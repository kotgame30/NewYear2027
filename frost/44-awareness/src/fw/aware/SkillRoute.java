package fw.aware;

import java.util.ArrayDeque;
import static fw.aware.SkillBook.all;

/** Snapshot of the cheapest prerequisite path and its alternatives for a locked skill. */
final class SkillRoute {
 private final String[] states=new String[all.length];
 private final String[][] edges=new String[all.length][];

 private SkillRoute(){}

 String state(int index){return states[index]==null?"unrelated":states[index];}
 String edge(int from,int to){
  var row=edges[to];
  return row==null||row[from]==null?"dim":row[from];
 }

 private static final class Plan {
  final int[] order,needs;
  final int[][][] selected;
  int next,size;

  Plan(int goal){
   order=new int[all.length];needs=new int[all.length];selected=new int[all.length][][];
   order[size++]=goal;needs[goal]=1;
  }
  Plan(Plan p){
   order=p.order.clone();needs=p.needs.clone();selected=p.selected.clone();
   next=p.next;size=p.size;
  }
  void choose(int node,int[][] group){
   selected[node]=group;
   for(var p:group){
    int parent=p[0];
    if(needs[parent]==0)order[size++]=parent;
    needs[parent]=Math.max(needs[parent],p[1]);
   }
  }
 }

 private static boolean complete(int[][] group,int[] ranks){
  for(var p:group)if(ranks[p[0]]<p[1])return false;
  return true;
 }

 static SkillRoute resolve(SkillBook book,int goal){
  if(!SkillBook.present(goal)||all[goal].b()==10||!book.locked(goal))return null;
  var route=new SkillRoute();
  int[] ranks=new int[all.length];
  for(int i=0;i<all.length;i++)ranks[i]=book.rank(i);
  var pending=new ArrayDeque<Plan>();
  pending.add(new Plan(goal));
  Plan best=null;
  int bestCost=Integer.MAX_VALUE;
  while(!pending.isEmpty()){
   var plan=pending.remove();
   while(plan.next<plan.size){
    int node=plan.order[plan.next++];
    var groups=all[node].req();
    if(groups.length==0)continue;
    int ready=-1;
    for(int j=0;j<groups.length;j++)if(complete(groups[j],ranks)){ready=j;break;}
    // Fork before choosing the first group. FIFO order breaks ties as in Aurora.
    if(ready<0)for(int j=1;j<groups.length;j++){
     var branch=new Plan(plan);
     branch.choose(node,groups[j]);
     pending.add(branch);
    }
    plan.choose(node,groups[ready<0?0:ready]);
   }
   int cost=0;
   for(int i=0;i<plan.size;i++){
    int node=plan.order[i];
    route.states[node]="optional";
    if(node!=goal){
     var prices=all[node].cost();
     for(int r=ranks[node];r<plan.needs[node]&&r<prices.length;r++)cost+=prices[r];
    }
    if(plan.selected[node]==null)continue;
    if(route.edges[node]==null)route.edges[node]=new String[all.length];
    for(var p:plan.selected[node])route.edges[node][p[0]]="option";
   }
   if(cost<bestCost){best=plan;bestCost=cost;}
  }
  for(int i=0;i<best.size;i++){
   int node=best.order[i];
   route.states[node]=node==goal?"destination":ranks[node]>=best.needs[node]?"fulfilled":
      book.locked(node)?"needed":"entry";
   if(best.selected[node]!=null)for(var p:best.selected[node])
    route.edges[node][p[0]]=ranks[p[0]]>=p[1]?"met":"path";
  }
  return route;
 }
}
