cmake_minimum_required(VERSION 3.22.1)
project(codellm CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# CRITIC: varianta debug a APK-ului pasează -DCMAKE_BUILD_TYPE=Debug,
# deci llama.cpp/ggml se compilau la -O0 — inferența pe telefon devenea
# de zeci de ori mai lentă (simptom confirmat: 32 tokeni prompt, bulă
# goală după 10 minute). Codul nativ se compilează ÎNTOTDEAUNA optimizat,
# indiferent de varianta APK; depanarea se face prin logcat.
set(CMAKE_BUILD_TYPE Release CACHE STRING "" FORCE)
add_compile_options(-O3 -DNDEBUG)

include(FetchContent)

# llama.cpp fixat la un tag verificat (29 decembrie 2026).
# Actualizarea tagului se face conștient, cu retestare în CI + pe telefon.
set(LLAMA_CPP_TAG "b13806")

set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
# Fără GGML_NATIVE (cross-compile), ggml ar cădea pe baseline armv8.0
# fără dotprod — foarte lent la cuantizări Q4. Țintim armv8.2-a+dotprod,
# prezent pe marea majoritate a telefoanelor arm64 din 2018 încoace.
# Telefoanele mai vechi de atât ar primi SIGILL; dacă apare cazul,
# se revine la armv8-a sau la GGML_CPU_ALL_VARIANTS + BACKEND_DL.
set(GGML_CPU_ARM_ARCH "armv8.2-a+dotprod" CACHE STRING "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)

FetchContent_Declare(
    llama_cpp
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG ${LLAMA_CPP_TAG}
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(llama_cpp)

add_library(codellm SHARED llama_jni.cpp)

target_include_directories(codellm PRIVATE
    ${llama_cpp_SOURCE_DIR}/include
    ${llama_cpp_SOURCE_DIR}/ggml/include
)

target_link_libraries(codellm
    llama
    ggml
    android
    log
)
