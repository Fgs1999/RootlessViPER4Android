set(NAM_ROOT "${CMAKE_CURRENT_LIST_DIR}/../../../../../third_party/NeuralAmpModelerCore")

if(NOT EXISTS "${NAM_ROOT}/NAM/dsp.h")
    message(FATAL_ERROR "NAM_ROOT does not point to NeuralAmpModelerCore: ${NAM_ROOT}")
endif()

set(NAM_CORE_SOURCES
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

add_library(
        nam
        SHARED
        ${NAM_CORE_SOURCES}
        ${CMAKE_CURRENT_LIST_DIR}/nam_jni.cpp
)

target_include_directories(nam PRIVATE
        ${NAM_ROOT}
        ${NAM_ROOT}/Dependencies/eigen
        ${NAM_ROOT}/Dependencies/nlohmann
)

target_compile_definitions(nam PRIVATE
        NAM_SAMPLE_FLOAT
        NAM_ENABLE_A2_FAST
        NAM_USE_INLINE_GEMM
)

target_compile_options(nam PRIVATE
        -fexceptions
        -frtti
        -O3
)

target_link_libraries(nam ${log-lib})

if(ANDROID)
    target_link_options(nam PRIVATE -Wl,-z,max-page-size=16384)
endif()

set_target_properties(nam PROPERTIES CXX_VISIBILITY_PRESET hidden)