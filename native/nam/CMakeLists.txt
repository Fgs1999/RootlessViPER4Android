cmake_minimum_required(VERSION 3.22)

project(nam VERSION 0.7.0 LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 20)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

if(NOT DEFINED NAM_ROOT)
    set(NAM_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../third_party/NeuralAmpModelerCore" CACHE PATH "Path to NeuralAmpModelerCore")
endif()

if(NOT EXISTS "${NAM_ROOT}/NAM/dsp.h")
    message(FATAL_ERROR "NAM_ROOT does not point to NeuralAmpModelerCore: ${NAM_ROOT}")
endif()

set(NAM_SOURCES
    ${NAM_ROOT}/NAM/activations.cpp
    ${NAM_ROOT}/NAM/container.cpp
    ${NAM_ROOT}/NAM/conv1d.cpp
    ${NAM_ROOT}/NAM/convnet.cpp
    ${NAM_ROOT}/NAM/dsp.cpp
    ${NAM_ROOT}/NAM/get_dsp.cpp
    ${NAM_ROOT}/NAM/linear.cpp
    ${NAM_ROOT}/NAM/lstm.cpp
    ${NAM_ROOT}/NAM/nam_file.cpp
    ${NAM_ROOT}/NAM/ring_buffer.cpp
    ${NAM_ROOT}/NAM/sequential.cpp
    ${NAM_ROOT}/NAM/standard/a2/model.cpp
    ${NAM_ROOT}/NAM/util.cpp
    ${NAM_ROOT}/NAM/wav.cpp
    ${NAM_ROOT}/NAM/wavenet/model.cpp
    ${NAM_ROOT}/NAM/wavenet/slimmable.cpp
)

add_library(nam SHARED ${NAM_SOURCES})

target_include_directories(nam PRIVATE
    ${NAM_ROOT}
    ${NAM_ROOT}/Dependencies/eigen
    ${NAM_ROOT}/Dependencies/nlohmann
)

target_compile_definitions(nam PRIVATE
    NAM_SAMPLE_FLOAT
    NAM_ENABLE_A2_FAST
)

# NAM Core uses exceptions in model parsing and construction.
target_compile_options(nam PRIVATE
    -fexceptions
    -frtti
)

if(CMAKE_BUILD_TYPE STREQUAL "Release" OR CMAKE_BUILD_TYPE STREQUAL "RelWithDebInfo")
    target_compile_options(nam PRIVATE -O3)
endif()

# Keep symbols hidden; JNI wrappers will be added in a later phase.
set_target_properties(nam PROPERTIES
    CXX_VISIBILITY_PRESET hidden
    VISIBILITY_INLINES_HIDDEN ON
)

if(ANDROID)
    # 16 KB page-size compatibility for Android 15+.
    target_link_options(nam PRIVATE -Wl,-z,max-page-size=16384)
endif()