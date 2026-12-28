cmake_minimum_required(VERSION 3.22.1)

Project(Winlator)

set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -Wno-unused-function -Wimplicit-function-declaration")
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O2")

include_directories(include)

add_library(winlator SHARED
            native_content_io.cpp
            src/drawable.c
            src/gpu_image.c
            src/gpu_helper.c
            src/process_helper.c
            src/sysvshared_memory.c
            src/xconnector_epoll.c
            src/xinput_stream.c
            src/xoutput_stream.c
            src/arrays.c
            src/ring_buffer.c
            src/ring_fence.c
            src/wine_registry_editor.c
            src/jni_registration.c
            vulkan.c
            vk/vk_dispatch.c
            vk/vk_image.c
            vk/vk_renderer.c
            vk/lsfg/lsfg_dll.c
            vk/lsfg/lsfg_dxbc.cpp
            vk/lsfg/lsfg_common.cpp
            vk/lsfg/lsfg_shaders.cpp
            vk/lsfg/lsfg_mipmaps.cpp
            vk/lsfg/lsfg_generate.cpp
            vk/lsfg/lsfg_alpha.cpp
            vk/lsfg/lsfg_beta.cpp
            vk/lsfg/lsfg_gamma.cpp
            vk/lsfg/lsfg_delta.cpp
            vk/lsfg/lsfg_chain.cpp
            vk/lsfg/lsfg_pacer.cpp
            vk/lsfg/vkr_lsfg.cpp
            vk/lsfg/lsfg_probe.c
            vk/lsfg/lsfg_jni.c)

add_dependencies(winlator winlator_shaders)

target_compile_definitions(winlator PRIVATE VK_USE_PLATFORM_ANDROID_KHR)
target_include_directories(winlator PRIVATE
        vk
        ${xz_SOURCE_DIR}/src/liblzma/api
        ${WINLATOR_GENERATED_DIR})
target_compile_features(winlator PRIVATE cxx_std_17)

target_link_libraries(winlator
                      log
                      android
                      jnigraphics
                      mediandk
                      vulkan
                      EGL
                      adrenotools
                      dxbc
                      libzstd_static
                      liblzma)