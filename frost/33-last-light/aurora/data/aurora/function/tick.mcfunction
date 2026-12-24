execute as @a[tag=aurora_init] unless entity @s[x=2086,y=52,z=-2881,dx=211,dy=138,dz=113] run function aurora:leave
execute unless entity @a[x=2080,y=48,z=-2887,dx=224,dy=150,dz=125] run return 0
function aurora:cache/init
execute if score solved llglass matches 1 if score gateTravel llglass matches ..35 run scoreboard players add gateTravel llglass 1
scoreboard players add clock llglass 1
execute if score clock llglass matches 100.. run scoreboard players set clock llglass 0
execute as @a[gamemode=!spectator,gamemode=!creative,tag=!aurora_init,x=2086,y=52,z=-2881,dx=211,dy=138,dz=113] run function aurora:entry
scoreboard players remove @a[scores={aurLock=2..}] aurLock 1
execute as @a[scores={aurLock=1}] unless score @s aurSneak matches 1.. run scoreboard players set @s aurLock 0
execute positioned 2255.2 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2256.0 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2256.8 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2257.6 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2258.4 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2259.2 146 -2840.02 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent"],width:0.81f,height:3.20f,response:1b}
execute positioned 2255.282 146.72 -2839.58 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_vent_crank,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_vent","aur_vent_crank"],width:1.12f,height:1.10f,response:1b}
execute as @e[type=minecraft:interaction,tag=aur_vent] at @s if data entity @s attack run function aurora:handle_vent
execute as @e[type=minecraft:interaction,tag=aur_vent] at @s if data entity @s interaction run function aurora:handle_vent
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2195.5 141 -2831.5 if entity @s[distance=..2.15] if entity @s[scores={aurSneak=1..,aurLock=0}] if score vent llglass matches 1 run function aurora:down
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2195.5 103 -2831.5 if entity @s[distance=..2.15] if entity @s[scores={aurSneak=1..,aurLock=0}] run function aurora:up
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2168.5 65 -2802.5 if entity @s[distance=..3.75] if entity @s[scores={aurSneak=1..,aurLock=0}] run function aurora:escape
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if entity @s[x=2200,y=65,z=-2834,dx=3,dy=3,dz=4] if score solved llglass matches 1 run scoreboard players set @s aurCross 50
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if entity @s[x=2198,y=65,z=-2834,dx=1,dy=3,dz=4] if score solved llglass matches 1 if score @s aurCross matches 1.. run tag @s add aurora_arena
scoreboard players remove @a[scores={aurCross=1..}] aurCross 1
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s unless entity @s[x=2136,y=60,z=-2864,dx=67,dy=40,dz=64] run tag @s remove aurora_arena
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if entity @s[tag=!aurora_arena,x=2138,y=60,z=-2862,dx=59,dy=39,dz=60] run function aurora:escape
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if entity @s[x=2088,y=58,z=-2866,dx=196,dy=50,dz=92] if score vent llglass matches 0 run function aurora:escape
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2206 103 -2832 if entity @s[distance=..30] if score heat llglass matches 0 run fill 2206 103 -2834 2206 106 -2830 packed_ice replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2206 103 -2832 if entity @s[distance=..30] if score heat llglass matches 0 run fill 2206 103 -2834 2206 106 -2830 packed_ice replace air
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2206 103 -2832 if entity @s[distance=..30] if score heat llglass matches 1 run fill 2206 103 -2834 2206 106 -2830 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2206 103 -2832 if entity @s[distance=..30] if score heat llglass matches 1 run fill 2206 103 -2834 2206 106 -2830 air replace packed_ice
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2255.5 103 -2831.5 if entity @s[distance=..1.8] if entity @s[scores={aurSneak=1..,aurLock=0}] if score solved llglass matches 1 run function aurora:stepback
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2202.5 103 -2831.5 if entity @s[distance=..1.8] if entity @s[scores={aurSneak=1..,aurLock=0}] if score solved llglass matches 1 run function aurora:stepout
execute positioned 2255.5 103 -2831.5 if entity @a[distance=..18] if score solved llglass matches 1 run particle minecraft:end_rod ~ ~0.3 ~ 0.35 0.08 0.35 0.01 1
execute positioned 2202.5 103 -2831.5 if entity @a[distance=..18] if score solved llglass matches 1 run particle minecraft:end_rod ~ ~0.3 ~ 0.35 0.08 0.35 0.01 1
execute positioned 2112.5 103.4 -2821.5 if entity @a[distance=..18] if score clock llglass matches 4..30 run particle minecraft:smoke ~ ~ ~ 0.4 0.25 0.6 0.01 2
execute positioned 2112.5 103.4 -2821.5 if entity @a[distance=..18] if score clock llglass matches 31..45 run particle minecraft:cloud ~ ~ ~ 0.4 0.54 0.65 0.06 6
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if score clock llglass matches 31..45 if entity @s[x=2112,y=103,z=-2823,dx=0,dy=1,dz=2] run damage @s 2 minecraft:hot_floor
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score gateTravel llglass matches 16.. run fill 2258 103 -2832 2258 106 -2832 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score gateTravel llglass matches 24.. run fill 2258 103 -2833 2258 106 -2833 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score gateTravel llglass matches 24.. run fill 2258 103 -2831 2258 106 -2831 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score gateTravel llglass matches 36.. run fill 2258 103 -2834 2258 106 -2834 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score gateTravel llglass matches 36.. run fill 2258 103 -2830 2258 106 -2830 air replace barrier
execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s positioned 2258 103 -2832 if entity @s[distance=..28] if score solved llglass matches 0 run fill 2258 103 -2834 2258 106 -2830 barrier replace air
execute positioned 2127.5 103 -2847.5 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_heat,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_heat"],width:2.00f,height:2.00f,response:1b}
execute as @e[type=minecraft:interaction,tag=aur_heat] at @s if data entity @s attack run function aurora:handle_heat
execute as @e[type=minecraft:interaction,tag=aur_heat] at @s if data entity @s interaction run function aurora:handle_heat
execute positioned 2234 103 -2822 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_mirror1,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_mirror1"],width:2.20f,height:3.80f,response:1b}
execute as @e[type=minecraft:interaction,tag=aur_mirror1] at @s if data entity @s attack run function aurora:handle_mirror1
execute as @e[type=minecraft:interaction,tag=aur_mirror1] at @s if data entity @s interaction run function aurora:handle_mirror1
execute positioned 2234 105 -2832 if entity @a[distance=..24] unless entity @e[type=minecraft:interaction,tag=aur_mirror2,distance=..0.2] run summon minecraft:interaction ~ ~ ~ {Tags:["aur_mirror2"],width:2.20f,height:3.80f,response:1b}
execute as @e[type=minecraft:interaction,tag=aur_mirror2] at @s if data entity @s attack run function aurora:handle_mirror2
execute as @e[type=minecraft:interaction,tag=aur_mirror2] at @s if data entity @s interaction run function aurora:handle_mirror2
execute unless score mirror1 llglass matches 1 run scoreboard players set focus llglass 0
execute unless score mirror2 llglass matches 1 run scoreboard players set focus llglass 0
execute if score heat llglass matches 1 if score mirror1 llglass matches 1 if score mirror2 llglass matches 1 if score solved llglass matches 0 run scoreboard players add focus llglass 1
execute if score heat llglass matches 1 if score mirror1 llglass matches 1 if score mirror2 llglass matches 1 if score solved llglass matches 0 if score focus llglass matches 24.. run function aurora:solve
scoreboard players set @a[tag=aurora_init] aurSneak 0
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 0 positioned ~-1 ~ ~ unless block ~ ~ ~ minecraft:polished_blackstone run setblock ~ ~ ~ minecraft:polished_blackstone
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 0 positioned ~ ~ ~ unless block ~ ~ ~ minecraft:polished_blackstone run setblock ~ ~ ~ minecraft:polished_blackstone
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 0 positioned ~1 ~ ~ unless block ~ ~ ~ minecraft:polished_blackstone run setblock ~ ~ ~ minecraft:polished_blackstone
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 1 positioned ~-1 ~ ~ unless block ~ ~ ~ minecraft:ochre_froglight run setblock ~ ~ ~ minecraft:ochre_froglight
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 1 positioned ~ ~ ~ unless block ~ ~ ~ minecraft:ochre_froglight run setblock ~ ~ ~ minecraft:ochre_froglight
execute positioned 2257 150 -2841 if entity @a[distance=..32] if score vent llglass matches 1 positioned ~1 ~ ~ unless block ~ ~ ~ minecraft:ochre_froglight run setblock ~ ~ ~ minecraft:ochre_froglight
execute positioned 2120 104 -2847 if entity @a[distance=..32] if score heat llglass matches 0 unless block ~ ~ ~ minecraft:air run setblock ~ ~ ~ minecraft:air
execute positioned 2120 104 -2847 if entity @a[distance=..32] if score heat llglass matches 1 unless block ~ ~ ~ minecraft:light[level=15] run setblock ~ ~ ~ minecraft:light[level=15]
execute positioned 2122 104 -2847 if entity @a[distance=..32] if score heat llglass matches 0 unless block ~ ~ ~ minecraft:air run setblock ~ ~ ~ minecraft:air
execute positioned 2122 104 -2847 if entity @a[distance=..32] if score heat llglass matches 1 unless block ~ ~ ~ minecraft:light[level=15] run setblock ~ ~ ~ minecraft:light[level=15]
execute positioned 2124 104 -2847 if entity @a[distance=..32] if score heat llglass matches 0 unless block ~ ~ ~ minecraft:air run setblock ~ ~ ~ minecraft:air
execute positioned 2124 104 -2847 if entity @a[distance=..32] if score heat llglass matches 1 unless block ~ ~ ~ minecraft:light[level=15] run setblock ~ ~ ~ minecraft:light[level=15]

execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s if entity @s[x=2167,y=66,z=-2798,dx=2,dy=5,dz=2] run function aurora:escape

