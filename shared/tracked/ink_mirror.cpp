#include <android/native_window_jni.h>
#include <arm_neon.h>
#include <cstdint>

namespace {
// ARGB integers in memory are BGRA. Mirror exactly once and write RGBA in
// ascending order so the display buffer never has to be read by the CPU.
void row(const uint8_t* src,int w,uint8_t* dst,int width) {
    if(w==width && w%8==0) {
        for(int x=0;x<w;x+=8) {
            auto px=vld4_u8(src+4*(w-8-x));
            uint8x8x4_t rgba={{vrev64_u8(px.val[2]),vrev64_u8(px.val[1]),
                               vrev64_u8(px.val[0]),vdup_n_u8(255)}};
            vst4_u8(dst+4*x,rgba);
        }
    }else{
        for(int x=0;x<width;x++) {
            auto* p=src+4*(w-1-x*w/width);
            *dst++=p[2]; *dst++=p[1]; *dst++=p[0]; *dst++=255;
        }
    }
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_xeo_InkMirror_draw(JNIEnv* env,jclass,jobject surface,jintArray pixels,jint w,jint h) {
    if(w<=0 || h<=0 || int64_t(w)*h!=env->GetArrayLength(pixels))return;
    auto* window=ANativeWindow_fromSurface(env,surface);
    if(!window)return;
    auto format=ANativeWindow_getFormat(window);
    if(format!=WINDOW_FORMAT_RGBA_8888 && format!=WINDOW_FORMAT_RGBX_8888)
        ANativeWindow_setBuffersGeometry(window,1280,720,WINDOW_FORMAT_RGBA_8888);
    ANativeWindow_Buffer buffer{};
    if(ANativeWindow_lock(window,&buffer,nullptr)==0) {
        if(buffer.format==WINDOW_FORMAT_RGBA_8888 || buffer.format==WINDOW_FORMAT_RGBX_8888) {
            auto* src=static_cast<uint8_t*>(env->GetPrimitiveArrayCritical(pixels,nullptr));
            if(src) {
                auto* dst=static_cast<uint8_t*>(buffer.bits);
                for(int y=0;y<buffer.height;y++)
                    row(src+4*(y*h/buffer.height)*w,w,dst+4*y*buffer.stride,buffer.width);
                env->ReleasePrimitiveArrayCritical(pixels,src,JNI_ABORT);
            }
        }
        ANativeWindow_unlockAndPost(window);
    }
    ANativeWindow_release(window);
}
