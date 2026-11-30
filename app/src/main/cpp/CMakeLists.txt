cmake_minimum_required(VERSION 3.22.1)
project("arshx_engine" LANGUAGES C CXX)
set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384")
foreach(opt LLAMA_BUILD_COMMON LLAMA_BUILD_TESTS LLAMA_BUILD_TOOLS LLAMA_BUILD_EXAMPLES
            LLAMA_BUILD_SERVER LLAMA_BUILD_APP LLAMA_CURL LLAMA_OPENSSL GGML_OPENMP GGML_LLAMAFILE GGML_NATIVE)
    set(${opt} OFF CACHE BOOL "" FORCE)
endforeach()
# Safe baseline for ARM64 phones from ~2019 onward (dot-product instructions).
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod" CACHE STRING "" FORCE)

add_subdirectory(llama.cpp)

add_library(arshx_engine SHARED engine.cpp)
target_include_directories(arshx_engine PRIVATE llama.cpp/include llama.cpp/ggml/include)
target_link_options(arshx_engine PRIVATE -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384)
target_link_libraries(arshx_engine llama android log)
