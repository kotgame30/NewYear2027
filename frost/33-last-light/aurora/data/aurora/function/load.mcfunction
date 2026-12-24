scoreboard objectives add llglass dummy
scoreboard objectives setdisplay sidebar.team.dark_blue llglass
scoreboard objectives add aurSneak minecraft.custom:minecraft.sneak_time
scoreboard objectives add aurLock dummy
scoreboard players add vent llglass 0
scoreboard players add heat llglass 0
scoreboard players add drain llglass 0
scoreboard players add purge llglass 0
scoreboard players add mirror1 llglass 0
scoreboard players add mirror2 llglass 0
scoreboard players add optLock llglass 0
# A solved 0.9.12 workshop remains solved after updating.
execute if score solved llglass matches 1 run scoreboard players set mirror1 llglass 2
execute if score solved llglass matches 1 run scoreboard players set mirror2 llglass 3
scoreboard players add solved llglass 0
scoreboard players add clock llglass 0

scoreboard players add gateTravel llglass 0

scoreboard objectives add llposts dummy
scoreboard players set nocturne llglass 1

