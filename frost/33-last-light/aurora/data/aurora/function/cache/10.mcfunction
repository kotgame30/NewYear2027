execute unless data block ~ ~ ~ LootTable unless data block ~ ~ ~ Items[0] run data merge block ~ ~ ~ {LootTable:"aurora:cache/south_cache"}
execute if data block ~ ~ ~ LootTable run scoreboard players set aurora_cache_10 llposts 1
execute if data block ~ ~ ~ Items[0] run scoreboard players set aurora_cache_10 llposts 1
