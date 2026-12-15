#ifdef __ANDROID__
#include <jni.h>
#endif
#include <btBulletDynamicsCommon.h>
#include <memory>
#include <vector>
#include <cmath>

namespace {
struct World {
    btDefaultCollisionConfiguration config;
    btCollisionDispatcher dispatcher{&config};
    btDbvtBroadphase broadphase;
    btSequentialImpulseConstraintSolver solver;
    btDiscreteDynamicsWorld scene{&dispatcher,&broadphase,&solver,&config};
    std::vector<std::unique_ptr<btCollisionShape>> shapes;
    std::vector<std::unique_ptr<btRigidBody>> bodies;
    btRigidBody *objects[11]{};
    int down=0;
    bool basket=false, made=false;
    btRigidBody* add(btCollisionShape* s,float mass,btVector3 pos,float bounce=.25f) {
        shapes.emplace_back(s);
        btVector3 inertia(0,0,0);
        if(mass)s->calculateLocalInertia(mass,inertia);
        auto b=new btRigidBody(mass,nullptr,s,inertia);
        bodies.emplace_back(b);
        btTransform transform;transform.setIdentity();transform.setOrigin(pos);
        b->setWorldTransform(transform);b->setRestitution(bounce);b->setFriction(.42f);
        scene.addRigidBody(b);return b;
    }
    World(bool hoops,int mask):basket(hoops){
        scene.setGravity(btVector3(0,-9.81,0));
        if(hoops){
            add(new btBoxShape({7,.08,10}),0,{0,-.08,-3},.85);
            add(new btBoxShape({.93,.58,.04}),0,{0,3.52,-5.39},.84);
            for(int i=0;i<28;i++){
                float a=SIMD_2_PI*i/28;
                add(new btSphereShape(.022),0,{.24f*cosf(a),3.05f,-5+.24f*sinf(a)},.75f);
            }
            objects[0]=add(new btSphereShape(.12),.62,{0,1.72,0},.88f);
        }else{
            add(new btBoxShape({.55,.1,10.4}),0,{0,-.1,-9.3},.36f);
            for(int side:{-1,1})add(new btBoxShape({.14,.06,10.4}),0,{side*.69f,-.15,-9.3});
            int n=0;
            for(int row=0;row<4;row++)for(int j=0;j<=row;j++,n++){
                if(mask&(1<<n))continue;
                auto pin=new btConvexHullShape();
                pin->setMargin(.002);
                for(auto pair:std::initializer_list<std::pair<float,float>>{
                        {-.15f,.032f},{-.045f,.061f},{.096f,.021f},{.177f,.033f},{.23f,.011f}}){
                    for(int k=0;k<12;k++) {
                        float a=SIMD_2_PI*k/12;
                        pin->addPoint({pair.second*cosf(a),pair.first,pair.second*sinf(a)});
                    }
                }
                objects[n+1]=add(pin,1.55,{(j-row*.5f)*.305f,.153f,-17.2f-row*.264f},.65f);
            }
            objects[0]=add(new btSphereShape(.109),6.6,{0,.11f,0},.55f);
            objects[0]->setFriction(.07f);
        }
        objects[0]->setCcdMotionThreshold(.04f);
        objects[0]->setCcdSweptSphereRadius(.098f);
    }
    ~World(){for(auto& b:bodies)scene.removeRigidBody(b.get());}
    void launch(float x,float vx,float vy,float vz){
        auto b=objects[0];
        b->getWorldTransform().getOrigin().setX(x);
        b->setLinearVelocity({vx,vy,vz}); b->setAngularVelocity({vy>0?9.f:vz/.109f,0,0});
        b->activate(true);
    }
    void step(float dt){
        for(int i=0;i<8 && dt>0;i++,dt-=1.f/120) {
            float y=objects[0]->getWorldTransform().getOrigin().y();
            scene.stepSimulation(std::min(dt,1.f/120),0);
            auto pos=objects[0]->getWorldTransform().getOrigin();
            if(basket && y>=3.05 && pos.y()<3.05 && pos.x()*pos.x()+(pos.z()+5)*(pos.z()+5)<.034f)made=true;
            if(!basket)for(int j=1;j<=10;j++)if(objects[j]){
                auto& m=objects[j]->getWorldTransform();
                if(m.getBasis()[1][1]<.66 || m.getOrigin().y()<.09)down|=1<<(j-1);
            }
        }
    }
};
}
#ifdef __ANDROID__
extern "C" JNIEXPORT jlong JNICALL Java_com_xeo_Physics_create(JNIEnv*,jclass,jboolean hoops,jint mask){
    return reinterpret_cast<jlong>(new World(hoops,mask));
}
extern "C" JNIEXPORT void JNICALL Java_com_xeo_Physics_destroy(JNIEnv*,jclass,jlong handle){
    delete reinterpret_cast<World*>(handle);
}
extern "C" JNIEXPORT void JNICALL Java_com_xeo_Physics_launch(JNIEnv*,jclass,jlong handle,jfloat x,jfloat vx,jfloat vy,jfloat vz){
    reinterpret_cast<World*>(handle)->launch(x,vx,vy,vz);
}
extern "C" JNIEXPORT jint JNICALL Java_com_xeo_Physics_update(JNIEnv* env,jclass,jlong handle,jfloat dt,jfloatArray output){
    auto& w=*reinterpret_cast<World*>(handle);
    w.step(dt);
    float data[176]{};
    for(int j=0;j<11;j++)if(w.objects[j])w.objects[j]->getWorldTransform().getOpenGLMatrix(data+16*j);
    env->SetFloatArrayRegion(output,0,176,data);
    return w.basket?w.made:w.down;
}
#endif
