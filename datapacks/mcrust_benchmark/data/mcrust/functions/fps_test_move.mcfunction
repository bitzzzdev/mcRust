# mcRust FPS Benchmark - Move tick (called by fps_test, reschedules itself)
scoreboard players add @s mcrust_fps_ticks 1

# Fixed path: move 0.5 blocks along X each tick (50 blocks over 100 ticks)
execute at @s run tp @s ~0.5 ~ ~

# Keep moving until 100 ticks, then stop and report
execute if score @s mcrust_fps_ticks matches ..99 run schedule function mcrust:fps_test_move 1t
execute if score @s mcrust_fps_ticks matches 100.. run store result score @s mcrust_fps_end run time query
execute if score @s mcrust_fps_ticks matches 100.. run tellraw @s [{"text":"FPS test complete: ","color":"gold"},{"score":{"name":"@s","objective":"mcrust_fps_end"},"color":"white"},{"text":" game ticks for 50 blocks","color":"gray"}]
