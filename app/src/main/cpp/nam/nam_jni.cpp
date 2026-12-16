#include <jni.h>

#include <cmath>
#include <filesystem>
#include <memory>
#include <stdexcept>
#include <string>
#include <vector>

#include "NAM/get_dsp.h"
#include "NAM/dsp.h"

namespace
{
struct NamHandle
{
    std::unique_ptr<nam::DSP> dsp;
    int inChannels = 0;
    int outChannels = 0;
    int maxFrames = 0;
    std::vector<std::vector<NAM_SAMPLE>> inBuffers;
    std::vector<std::vector<NAM_SAMPLE>> outBuffers;
    std::vector<NAM_SAMPLE*> inPointers;
    std::vector<NAM_SAMPLE*> outPointers;
    std::vector<float> inputInterleaved;
    std::vector<float> outputInterleaved;
};

void throwRuntimeException(JNIEnv* env, const char* message)
{
    jclass exceptionClass = env->FindClass("java/lang/RuntimeException");
    if (exceptionClass != nullptr)
    {
        env->ThrowNew(exceptionClass, message);
    }
}

NamHandle* asHandle(jlong handle)
{
    return reinterpret_cast<NamHandle*>(handle);
}
} // namespace

extern "C" JNIEXPORT jlong JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeCreate(
    JNIEnv* env, jobject /*thiz*/, jstring modelPath, jdouble sampleRate, jint maxBufferSize)
{
    if (modelPath == nullptr || maxBufferSize <= 0)
    {
        throwRuntimeException(env, "Invalid NAM create arguments");
        return 0;
    }

    const char* utfPath = env->GetStringUTFChars(modelPath, nullptr);
    std::string path = utfPath != nullptr ? utfPath : "";
    env->ReleaseStringUTFChars(modelPath, utfPath);

    try
    {
        nam::DspLoadOptions options;
        options.prewarm = false;

        const std::filesystem::path modelPathFs(path);
        auto dsp = nam::get_dsp(modelPathFs, options);
        if (!dsp)
        {
            throw std::runtime_error("NAM model could not be loaded");
        }

        const int inputChannels = dsp->NumInputChannels();
        const int outputChannels = dsp->NumOutputChannels();
        dsp->Reset(sampleRate, maxBufferSize);

        auto* handle = new NamHandle();
        handle->dsp = std::move(dsp);
        handle->inChannels = inputChannels;
        handle->outChannels = outputChannels;
        handle->maxFrames = maxBufferSize;
        handle->inBuffers.assign(inputChannels, std::vector<NAM_SAMPLE>(maxBufferSize));
        handle->outBuffers.assign(outputChannels, std::vector<NAM_SAMPLE>(maxBufferSize));
        handle->inPointers.resize(inputChannels);
        handle->outPointers.resize(outputChannels);
        for (int channel = 0; channel < inputChannels; ++channel)
        {
            handle->inPointers[channel] = handle->inBuffers[channel].data();
        }
        for (int channel = 0; channel < outputChannels; ++channel)
        {
            handle->outPointers[channel] = handle->outBuffers[channel].data();
        }
        handle->inputInterleaved.resize(static_cast<size_t>(maxBufferSize) * inputChannels);
        handle->outputInterleaved.resize(static_cast<size_t>(maxBufferSize) * outputChannels);

        return reinterpret_cast<jlong>(handle);
    }
    catch (const std::exception& exception)
    {
        throwRuntimeException(env, exception.what());
        return 0;
    }
    catch (...)
    {
        throwRuntimeException(env, "Unknown error while creating NAM instance");
        return 0;
    }
}

extern "C" JNIEXPORT jdouble JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeExpectedSampleRate(
    JNIEnv* env, jobject /*thiz*/, jlong handle)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr)
    {
        throwRuntimeException(env, "NAM instance is not available");
        return 0.0;
    }

    return nativeHandle->dsp->GetExpectedSampleRate();
}

extern "C" JNIEXPORT jint JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeInputChannels(
    JNIEnv* env, jobject /*thiz*/, jlong handle)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr)
    {
        throwRuntimeException(env, "NAM instance is not available");
        return 0;
    }

    return nativeHandle->inChannels;
}

extern "C" JNIEXPORT jint JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeOutputChannels(
    JNIEnv* env, jobject /*thiz*/, jlong handle)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr)
    {
        throwRuntimeException(env, "NAM instance is not available");
        return 0;
    }

    return nativeHandle->outChannels;
}

extern "C" JNIEXPORT jint JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeMaxBufferSize(
    JNIEnv* env, jobject /*thiz*/, jlong handle)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr)
    {
        throwRuntimeException(env, "NAM instance is not available");
        return 0;
    }

    return nativeHandle->maxFrames;
}

extern "C" JNIEXPORT jint JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeProcess(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jfloatArray input, jfloatArray output, jint frames)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr)
    {
        throwRuntimeException(env, "NAM instance is not available");
        return 0;
    }
    if (input == nullptr || output == nullptr || frames <= 0)
    {
        throwRuntimeException(env, "Invalid NAM process arguments");
        return 0;
    }
    if (frames > nativeHandle->maxFrames)
    {
        throwRuntimeException(env, "NAM block size exceeds the configured maximum");
        return 0;
    }

    const jsize inputLength = env->GetArrayLength(input);
    const jsize outputLength = env->GetArrayLength(output);
    const jsize requiredInputLength = frames * nativeHandle->inChannels;
    const jsize requiredOutputLength = frames * nativeHandle->outChannels;

    if (inputLength < requiredInputLength || outputLength < requiredOutputLength)
    {
        throwRuntimeException(env, "NAM input or output array is too small");
        return 0;
    }

    try
    {
        env->GetFloatArrayRegion(input, 0, requiredInputLength, nativeHandle->inputInterleaved.data());

        for (int channel = 0; channel < nativeHandle->inChannels; ++channel)
        {
            for (int frame = 0; frame < frames; ++frame)
            {
                nativeHandle->inBuffers[channel][frame] =
                    nativeHandle->inputInterleaved[static_cast<size_t>(frame) * nativeHandle->inChannels + channel];
            }
        }

        nativeHandle->dsp->process(
            nativeHandle->inPointers.data(), nativeHandle->outPointers.data(), frames);

        bool finite = true;
        for (int channel = 0; channel < nativeHandle->outChannels; ++channel)
        {
            for (int frame = 0; frame < frames; ++frame)
            {
                const float value = static_cast<float>(nativeHandle->outBuffers[channel][frame]);
                if (!std::isfinite(value))
                {
                    finite = false;
                }
                nativeHandle->outputInterleaved[static_cast<size_t>(frame) * nativeHandle->outChannels + channel] = value;
            }
        }

        if (!finite)
        {
            // Silence the output so it never contaminates the downstream engine.
            for (jsize i = 0; i < requiredOutputLength; ++i)
            {
                nativeHandle->outputInterleaved[i] = 0.0f;
            }
            env->SetFloatArrayRegion(output, 0, requiredOutputLength, nativeHandle->outputInterleaved.data());
            return 1;
        }

        env->SetFloatArrayRegion(output, 0, requiredOutputLength, nativeHandle->outputInterleaved.data());
        return 0;
    }
    catch (const std::exception& exception)
    {
        throwRuntimeException(env, exception.what());
        return 0;
    }
    catch (...)
    {
        throwRuntimeException(env, "Unknown error while processing NAM audio");
        return 0;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeReset(
    JNIEnv* env, jobject /*thiz*/, jlong handle, jdouble sampleRate, jint maxBufferSize)
{
    NamHandle* nativeHandle = asHandle(handle);
    if (nativeHandle == nullptr || nativeHandle->dsp == nullptr || maxBufferSize <= 0)
    {
        throwRuntimeException(env, "Invalid NAM reset arguments");
        return;
    }

    try
    {
        nativeHandle->dsp->Reset(sampleRate, maxBufferSize);

        if (maxBufferSize != nativeHandle->maxFrames)
        {
            nativeHandle->maxFrames = maxBufferSize;
            nativeHandle->inBuffers.assign(
                nativeHandle->inChannels, std::vector<NAM_SAMPLE>(maxBufferSize));
            nativeHandle->outBuffers.assign(
                nativeHandle->outChannels, std::vector<NAM_SAMPLE>(maxBufferSize));
            for (int channel = 0; channel < nativeHandle->inChannels; ++channel)
            {
                nativeHandle->inPointers[channel] = nativeHandle->inBuffers[channel].data();
            }
            for (int channel = 0; channel < nativeHandle->outChannels; ++channel)
            {
                nativeHandle->outPointers[channel] = nativeHandle->outBuffers[channel].data();
            }
            nativeHandle->inputInterleaved.resize(
                static_cast<size_t>(maxBufferSize) * nativeHandle->inChannels);
            nativeHandle->outputInterleaved.resize(
                static_cast<size_t>(maxBufferSize) * nativeHandle->outChannels);
        }
    }
    catch (const std::exception& exception)
    {
        throwRuntimeException(env, exception.what());
    }
    catch (...)
    {
        throwRuntimeException(env, "Unknown error while resetting NAM");
    }
}

extern "C" JNIEXPORT void JNICALL
Java_me_timschneeberger_rootlessjamesdsp_nam_NamNative_nativeDestroy(
    JNIEnv* /*env*/, jobject /*thiz*/, jlong handle)
{
    delete asHandle(handle);
}