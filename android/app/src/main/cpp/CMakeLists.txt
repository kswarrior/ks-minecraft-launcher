cmake_minimum_required(VERSION 3.22.1)
project(ks_game_host LANGUAGES C CXX)

add_library(ks_game_host SHARED ks_game_host.c fullbright.cpp fps_hook.cpp inventory_hook.cpp)
target_compile_features(ks_game_host PRIVATE cxx_std_17)
target_link_libraries(ks_game_host log dl)
target_link_options(ks_game_host PRIVATE "-Wl,-z,max-page-size=16384")
