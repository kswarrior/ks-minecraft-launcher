cmake_minimum_required(VERSION 3.22.1)
project(ks_game_host LANGUAGES C)

add_library(ks_game_host SHARED ks_game_host.c)
target_link_libraries(ks_game_host log)
target_link_options(ks_game_host PRIVATE "-Wl,-z,max-page-size=16384")
