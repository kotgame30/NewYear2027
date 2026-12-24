scoreboard players set optLock llglass 10
scoreboard players set focus llglass 0
scoreboard players add mirror2 llglass 1
execute if score mirror2 llglass matches 4.. run scoreboard players set mirror2 llglass 0
# Shared rack. The far wheel rolls the near holder back one notch.
scoreboard players remove mirror1 llglass 1
execute if score mirror1 llglass matches ..-1 run scoreboard players set mirror1 llglass 3
execute positioned 2234 105 -2822 run playsound minecraft:block.copper_bulb.turn_off block @a[distance=..20] ~ ~ ~ 1 0.65
playsound minecraft:block.copper_bulb.turn_on block @a[distance=..20] ~ ~ ~ 1 0.75
execute if score mirror2 llglass matches 3 run playsound minecraft:block.amethyst_block.chime block @a[distance=..18] ~ ~ ~ 1 1.4
