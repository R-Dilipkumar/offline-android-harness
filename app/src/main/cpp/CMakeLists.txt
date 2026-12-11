cmake_minimum_required(VERSION 3.31)

project("companion" LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED true)

# arm64 settings. llama.cpp's own Android example turns OpenMP on, but on the POCO X7 Pro
# (Dimensity 8400) OpenMP made prompt reading ~8% and writing ~10% slower (bench, 2026-11-01).
if(ANDROID_ABI STREQUAL "arm64-v8a")
  set(GGML_SYSTEM_ARCH "ARM")
  set(GGML_CPU_KLEIDIAI ON)
endif()
set(GGML_OPENMP OFF)

set(LLAMA_SRC ${CMAKE_CURRENT_LIST_DIR}/../../../../third_party/llama.cpp)
add_subdirectory(${LLAMA_SRC} build-llama)

add_library(${CMAKE_PROJECT_NAME} SHARED companion_jni.cpp)

target_include_directories(${CMAKE_PROJECT_NAME} PRIVATE
        ${LLAMA_SRC}/include
        ${LLAMA_SRC}/common
        ${LLAMA_SRC}/ggml/include)

target_link_libraries(${CMAKE_PROJECT_NAME} llama llama-common android log)
