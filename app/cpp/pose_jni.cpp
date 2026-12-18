#include "pose_decode.h"
#include "display_yuv.h"
#include <jni.h>
#include <rknn_api.h>
#include <android/log.h>
#include <memory>
#include <stdexcept>
#include <string>

namespace {
void check(int rc, const char* stage) {
    if (rc!=RKNN_SUCC) throw std::runtime_error(std::string(stage)+" rc="+std::to_string(rc));
}
struct Engine {
    rknn_context ctx=0;
    std::array<rknn_tensor_attr,4> attrs{};
    std::string versions;
    ~Engine() { if (ctx) rknn_destroy(ctx); }

    void load(void* model, uint32_t bytes) {
        check(rknn_init(&ctx,model,bytes,0,nullptr),"rknn_init");
        rknn_sdk_version v{};
        check(rknn_query(ctx,RKNN_QUERY_SDK_VERSION,&v,sizeof(v)),"SDK version");
        versions=std::string(v.api_version)+"|"+v.drv_version;
        rknn_input_output_num count{};
        check(rknn_query(ctx,RKNN_QUERY_IN_OUT_NUM,&count,sizeof(count)),"tensor counts");
        if (count.n_input!=1 || count.n_output!=4) throw std::runtime_error("Unexpected tensor count");
        const uint32_t expected[][4]={{1,640,640,3},{1,65,80,80},{1,65,40,40},
                                        {1,65,20,20},{1,17,3,8400}};
        rknn_tensor_attr input{};
        for (int i=0;i<5;++i) {
            auto& a=i==0?input:attrs[i-1];
            a.index=i==0?0:i-1;
            check(rknn_query(ctx,i==0?RKNN_QUERY_INPUT_ATTR:RKNN_QUERY_OUTPUT_ATTR,&a,sizeof(a)),"tensor attrs");
            __android_log_print(ANDROID_LOG_INFO,"RomPose","%s %u×%u×%u×%u type=%d",
                a.name,a.dims[0],a.dims[1],a.dims[2],a.dims[3],a.type);
            if(a.n_dims!=4 || !std::equal(a.dims,a.dims+4,expected[i]) ||
               a.type!=(i==4?RKNN_TENSOR_FLOAT16:RKNN_TENSOR_INT8))
                throw std::runtime_error("Unexpected pose tensor "+std::to_string(i));
        }
    }
    std::vector<pose::Person> run(void* rgb) {
        rknn_input in{};
        in.size=pose::side*pose::side*3;
        in.buf=rgb;
        in.type=RKNN_TENSOR_UINT8;
        in.fmt=RKNN_TENSOR_NHWC;
        check(rknn_inputs_set(ctx,1,&in),"inputs_set");
        check(rknn_run(ctx,nullptr),"run");
        rknn_output out[4]{};
        for(int i=0;i<4;i++) out[i].index=i;
        check(rknn_outputs_get(ctx,4,out,nullptr),"outputs_get");
        struct Release {
            rknn_context ctx;
            rknn_output* out;
            ~Release(){ rknn_outputs_release(ctx,4,out); }
        } release{ctx,out};
        pose::MixedHeads data{};
        for(int i=0;i<4;++i) {
            if(!out[i].buf || out[i].size!=attrs[i].n_elems*(i==3?2:1))
                throw std::runtime_error("Truncated output "+std::to_string(i));
            if(i==3) {
                data.keypoints=static_cast<const _Float16*>(out[i].buf);
            } else {
                if(!(attrs[i].scale>0) || attrs[i].qnt_type!=RKNN_TENSOR_QNT_AFFINE_ASYMMETRIC)
                    throw std::runtime_error("Unexpected quantization");
                data.logits[i]=static_cast<const int8_t*>(out[i].buf);
                data.scales[i]=attrs[i].scale;
                data.zeros[i]=attrs[i].zp;
            }
        }
        return pose::decodeHeads(data);
    }
};
void fail(JNIEnv* env,const char* what) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"),what);
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_dev_romlive_debug_PoseEngine_open(JNIEnv* env,jclass,jobject model) {
    try {
        auto engine=std::make_unique<Engine>();
        auto size=env->GetDirectBufferCapacity(model);
        if(size<=0 || size>INT32_MAX) throw std::runtime_error("Invalid model buffer");
        engine->load(env->GetDirectBufferAddress(model),static_cast<uint32_t>(size));
        return reinterpret_cast<jlong>(engine.release());
    } catch(const std::exception& e) { fail(env,e.what()); return 0; }
}

extern "C" JNIEXPORT jstring JNICALL
Java_dev_romlive_debug_PoseEngine_versions(JNIEnv* env,jclass,jlong handle) {
    return env->NewStringUTF(reinterpret_cast<Engine*>(handle)->versions.c_str());
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_dev_romlive_debug_PoseEngine_infer(JNIEnv* env,jclass,jlong handle,jobject rgb) {
    try {
        if(!handle || env->GetDirectBufferCapacity(rgb)!=pose::side*pose::side*3)
            throw std::runtime_error("Invalid pose input");
        auto persons=reinterpret_cast<Engine*>(handle)->run(env->GetDirectBufferAddress(rgb));
        std::vector<float> values;
        for (const auto& p:persons) {
            const auto& b=p.box;
            values.insert(values.end(),{b.x1,b.y1,b.x2,b.y2,b.score});
            values.insert(values.end(),p.points.begin(),p.points.end());
        }
        jfloatArray result=env->NewFloatArray(values.size());
        if(result && !values.empty()) env->SetFloatArrayRegion(result,0,values.size(),values.data());
        return result;
    } catch(const std::exception& e) { fail(env,e.what()); return nullptr; }
}

extern "C" JNIEXPORT void JNICALL
Java_dev_romlive_debug_PoseEngine_release(JNIEnv*,jclass,jlong handle) {
    delete reinterpret_cast<Engine*>(handle);
}

extern "C" JNIEXPORT jint JNICALL
Java_dev_romlive_debug_PoseEngine_pack(JNIEnv* env,jclass,jobject y,jint yr,jint yp,
    jobject u,jint ur,jint up,jobject v,jint vr,jint vp,jint w,jint h,jboolean inverted,jobject dst,jobject display) {
    auto plane=[&](jobject buffer,int row,int pixel) {
        return pose::Plane{static_cast<const uint8_t*>(env->GetDirectBufferAddress(buffer)),
                           env->GetDirectBufferCapacity(buffer),row,pixel};
    };
    auto yy=plane(y,yr,yp),uu=plane(u,ur,up),vv=plane(v,vr,vp);
    if(display && (w!=pose::display::width || h!=pose::display::height ||
        !pose::display::copy420(yy,uu,vv,static_cast<uint8_t*>(env->GetDirectBufferAddress(display)),
                               env->GetDirectBufferCapacity(display))))return 0;
    return pose::packRGB(yy,uu,vv,w,h,inverted,
        static_cast<uint8_t*>(env->GetDirectBufferAddress(dst)),env->GetDirectBufferCapacity(dst));
}

extern "C" JNIEXPORT void JNICALL
Java_dev_romlive_debug_DisplayFrame_render(JNIEnv* env,jclass,jobject buffer,jboolean inverted,
        jfloat left,jfloat top,jfloat w,jfloat h,jintArray argb,jint ow,jint oh) {
    auto* src=static_cast<const uint8_t*>(env->GetDirectBufferAddress(buffer));
    if(!src || env->GetDirectBufferCapacity(buffer)<pose::display::bytes ||
       ow<=0 || ow>pose::display::width || oh<=0 || oh>pose::display::height ||
       env->GetArrayLength(argb)!=ow*oh || !(w>0 && w<=1281 && h>0 && h<=721 &&
       left>=-1 && top>=-1 && left+w<=1281 && top+h<=721)) {
        env->ThrowNew(env->FindClass("java/lang/IllegalArgumentException"),"Display frame bounds");
        return;
    }
    auto* out=static_cast<jint*>(env->GetPrimitiveArrayCritical(argb,nullptr));
    if(!out)return;
    pose::display::render(src,inverted,left,top,w,h,out,ow,oh);
    env->ReleasePrimitiveArrayCritical(argb,out,0);
}
