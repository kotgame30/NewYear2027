"""Optional offline cross-check of the shipped calculator. Python 3 and node on PATH."""
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import bench_planner
import night_balance as m

with tempfile.TemporaryDirectory() as work:
    target = Path(work) / "Workshop.html"
    bench_planner.export(target)
    code = re.search(r"<script>(.*?)</script>", target.read_text("utf8"), re.S)[1]
subprocess.run(["node", "--check"], input=code.encode(), check=True)
# Run the calculator before it connects to the browser. No DOM shim or remote code.
raw = code.split("const label=")[0] + """
const run=(q,ix)=>{
    const trim=['snow_block','gold_nugget','lapis_lazuli'][ix%3];
    return calc(q,trim,ix>2,ix>2?{"frostbases:board":4,iron_ingot:3,"create:iron_sheet":2,"frostbases:pack":1}:{});
};
if(waterPlan(7,13,4,{}).tanks!==2||waterPlan(7,13,4,{}).pumps!==1||
   waterPlan(4,5,3,{sluice:1}).tanks||waterPlan(400,200,5,{}).valid)throw Error("reservoir plan");
const sets=[...Object.values(D.presets),...Object.keys(D.loads).map(k=>({[k]:1})),
  ...Object.keys(D.loads).map(k=>({[k]:13})),Object.fromEntries(Object.keys(D.loads).map(k=>[k,33]))];
console.log(JSON.stringify({orders:sets.map(q=>[q,[0,1,2,3,4,5].map(n=>run(q,n))]),grids:D.shapes}));
"""
res = json.loads(subprocess.run(["node"], input=raw.encode(), capture_output=True, check=True).stdout)
for name, cells in res["grids"].items():
    assert m.Counter(a for a in cells if a) == m.CRAFTS["frostbases:"+name][1], name
    if name+"_standard" in m.recipes:
        for variant, part in [("standard","snow_block"), ("phineas","lapis_lazuli"), ("despicable","gold_nugget")]:
            recipe = m.recipes[name+"_"+variant]
            for i, row in enumerate(m.normalized(recipe)):
                for j, allowed in enumerate(row):
                    cell = cells[i*3+j]
                    if cell == "snow_block":
                        cell = part
                    if not allowed:
                        assert not cell
                    else:
                        assert "minecraft:"+cell in allowed or cell in allowed, (name, cell, allowed)

for setup, results in res["orders"]:
    for skin, row in enumerate(results):
        ready=skin>2
        stock={"frostbases:board":4,"iron_ingot":3,"create:iron_sheet":2,"frostbases:pack":1} if ready else {}
        cost=m.bill(setup,["snow_block","gold_nugget","lapis_lazuli"][skin%3],ready,stock)
        stats=m.power(setup)
        assert row["solder"]==sum(m.PROCESS[k]["fe"]*j["batches"] for k,j in row["jobs"].items() if k in m.PROCESS)
        assert row["costs"] == +cost, (skin, setup, row["costs"], cost)
        assert row["e"] == [stats[a] for a in ("idle","alarm","peak","capacity","out","source","variable_peak")], setup
        if setup == m.cases["Стена с бойницей"]:
            assert row["jobs"]["steel"] == {"total":12, "count":8, "batches":2, "unused":4}
            assert row["left"]["frostbases:steel"]==4
print("Checked", len(res["orders"])*6, "bills + load and", len(res["grids"]), "craft grids")
