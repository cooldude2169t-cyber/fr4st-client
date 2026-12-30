cmake_minimum_required(VERSION 3.20)
project(Fr4stNative LANGUAGES CXX)

find_package(JNI REQUIRED)

add_library(Fr4stNative SHARED src/main/cpp/fr4st_native.cpp)
target_include_directories(Fr4stNative PRIVATE ${JNI_INCLUDE_DIRS})
target_compile_features(Fr4stNative PRIVATE cxx_std_17)
set_target_properties(Fr4stNative PROPERTIES
    OUTPUT_NAME "Fr4stNative"
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN YES
)
