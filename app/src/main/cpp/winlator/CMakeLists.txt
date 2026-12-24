cmake_minimum_required(VERSION 3.22.1)

Project(Winlator)

set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -O2 -Wno-unused-function -Wimplicit-function-declaration")

include_directories(include)

add_library(winlator SHARED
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
                      dxbc)

# FakeInput evdev shim: preloaded into the guest (box64) process, intercepts
# libc open/read/ioctl to expose shared-memory ring buffers as /dev/input/eventX.
#
# The guest runs box64 under glibc (ld-linux-aarch64.so.1), so this shim must
# be a glibc ARM64 shared object, NOT an NDK/bionic one. Build it separately
# with the glibc cross toolchain:
#   ./build_fakeinput_glibc.sh
# and ship the resulting libfakeinput.so inside the rootfs
# (<rootfs>/usr/lib/libfakeinput.so). The APK must not carry a bionic copy.