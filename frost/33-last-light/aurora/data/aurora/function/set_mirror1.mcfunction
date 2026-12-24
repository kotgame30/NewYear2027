scoreboard players set optLock llglass 10
scoreboard players set focus llglass 0
scoreboard players add mirror1 llglass 1
execute if score mirror1 llglass matches 4.. run scoreboard players set mirror1 llglass 0
playsound minecraft:block.copper_bulb.turn_on block @a[distance=..20] ~ ~ ~ 1 0.75
execute if score mirror1 llglass matches 2 run playsound minecraft:block.amethyst_block.chime block @a[distance=..18] ~ ~ ~ 1 1.4
