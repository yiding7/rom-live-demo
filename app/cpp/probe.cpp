#include <jni.h>
#include <cstdint>

// Sample the Y plane on a regular grid. The caller owns the Image for this call.
extern "C" JNIEXPORT jlong JNICALL
Java_dev_romlive_debug_Capture_sample(JNIEnv* env, jclass, jobject plane, jint width,
                                   jint height, jint rowStride, jint pixelStride) {
    const auto* data = static_cast<const uint8_t*>(env->GetDirectBufferAddress(plane));
    const auto bytes = env->GetDirectBufferCapacity(plane);
    if (!data || width <= 0 || height <= 0 || rowStride <= 0 || pixelStride <= 0 ||
        int64_t(height - 1) * rowStride + int64_t(width - 1) * pixelStride >= bytes)
        return -1;
    uint64_t sum = 0, count = 0;
    uint32_t hash = 2166136261u;
    for (int64_t y = 0; y < height; y += 8) {
        for (int64_t x = 0; x < width; x += 8) {
            const auto sample = data[y * rowStride + x * pixelStride];
            sum += sample;
            hash = (hash ^ sample) * 16777619u;
            ++count;
        }
    }
    // High word: mean in tenths. Low word: FNV-1a for adjacent sample comparison.
    return (jlong((sum * 10 + count / 2) / count) << 32) | hash;
}
