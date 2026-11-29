# Install script for directory: /data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml

# Set the install prefix
if(NOT DEFINED CMAKE_INSTALL_PREFIX)
  set(CMAKE_INSTALL_PREFIX "/usr/local")
endif()
string(REGEX REPLACE "/$" "" CMAKE_INSTALL_PREFIX "${CMAKE_INSTALL_PREFIX}")

# Set the install configuration name.
if(NOT DEFINED CMAKE_INSTALL_CONFIG_NAME)
  if(BUILD_TYPE)
    string(REGEX REPLACE "^[^A-Za-z0-9_]+" ""
           CMAKE_INSTALL_CONFIG_NAME "${BUILD_TYPE}")
  else()
    set(CMAKE_INSTALL_CONFIG_NAME "Release")
  endif()
  message(STATUS "Install configuration: \"${CMAKE_INSTALL_CONFIG_NAME}\"")
endif()

# Set the component getting installed.
if(NOT CMAKE_INSTALL_COMPONENT)
  if(COMPONENT)
    message(STATUS "Install component: \"${COMPONENT}\"")
    set(CMAKE_INSTALL_COMPONENT "${COMPONENT}")
  else()
    set(CMAKE_INSTALL_COMPONENT)
  endif()
endif()

# Install shared libraries without execute permission?
if(NOT DEFINED CMAKE_INSTALL_SO_NO_EXE)
  set(CMAKE_INSTALL_SO_NO_EXE "0")
endif()

# Is this installation the result of a crosscompile?
if(NOT DEFINED CMAKE_CROSSCOMPILING)
  set(CMAKE_CROSSCOMPILING "TRUE")
endif()

# Set path to fallback-tool for dependency-resolution.
if(NOT DEFINED CMAKE_OBJDUMP)
  set(CMAKE_OBJDUMP "/data/data/com.termux/files/home/android-ndk-r29/toolchains/llvm/prebuilt/linux-aarch64/bin/llvm-objdump")
endif()

if(NOT CMAKE_INSTALL_LOCAL_ONLY)
  # Include the install script for the subdirectory.
  include("/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/src/cmake_install.cmake")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib" TYPE STATIC_LIBRARY FILES "/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/src/libggml.a")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/include" TYPE FILE FILES
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-cpu.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-alloc.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-backend.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-blas.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-cann.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-cpp.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-cuda.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-opt.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-metal.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-rpc.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-virtgpu.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-sycl.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-vulkan.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-webgpu.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-zendnn.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/ggml-openvino.h"
    "/data/data/com.termux/files/home/ArshX/app/src/main/cpp/llama.cpp/ggml/include/gguf.h"
    )
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib" TYPE STATIC_LIBRARY FILES "/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/src/libggml-base.a")
endif()

if(CMAKE_INSTALL_COMPONENT STREQUAL "Unspecified" OR NOT CMAKE_INSTALL_COMPONENT)
  file(INSTALL DESTINATION "${CMAKE_INSTALL_PREFIX}/lib/cmake/ggml" TYPE FILE FILES
    "/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/ggml-config.cmake"
    "/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/ggml-config-version.cmake"
    )
endif()

string(REPLACE ";" "\n" CMAKE_INSTALL_MANIFEST_CONTENT
       "${CMAKE_INSTALL_MANIFEST_FILES}")
if(CMAKE_INSTALL_LOCAL_ONLY)
  file(WRITE "/data/data/com.termux/files/home/ArshX/app/.cxx/Release/1e1l4w3s/arm64-v8a/llama.cpp/ggml/install_local_manifest.txt"
     "${CMAKE_INSTALL_MANIFEST_CONTENT}")
endif()
