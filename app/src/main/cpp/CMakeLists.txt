cmake_minimum_required(VERSION 3.22.1)
project(rafa_dsp)

find_package(oboe REQUIRED CONFIG)
add_library(rafa_dsp SHARED RafaDsp.cpp)
target_compile_features(rafa_dsp PRIVATE cxx_std_17)
target_compile_options(rafa_dsp PRIVATE -Wall -Wextra -Werror=return-type)
find_library(log-lib log)
target_link_libraries(rafa_dsp PRIVATE oboe ${log-lib})
