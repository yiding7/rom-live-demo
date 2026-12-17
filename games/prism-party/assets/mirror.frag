#version 300 es
precision highp float;
in vec2 uv;
out vec4 color;
uniform sampler2D luma,cb,cr,history,older;
uniform float time;
uniform bool inverted;
uniform int mode,stepU,stepV;

float channel(sampler2D plane,ivec2 at,int stride) {
    return texelFetch(plane,ivec2(at.x*stride,at.y),0).r-.5;
}
vec3 camera(vec2 q) {
    q=clamp(q,vec2(.001),vec2(.998));
    ivec2 pixel=ivec2(q*vec2(640,360));
    float y=1.164*(texture(luma,q).r-.0625);
    float u=channel(cb,pixel,stepU),v=channel(cr,pixel,stepV);
    return vec3(y+1.596*v,y-.392*u-.813*v,y+2.017*u);
}
void main() {
    // GL bottom-up UV to top-down camera rows, then horizontal mirror.
    vec2 q=inverted?uv:1.-uv, p=(q-.5)*vec2(1.778,1.);
    float r=length(p);
    float motion=smoothstep(.06,.29,abs(texture(history,q).r-texture(luma,q).r));
    if(mode==0) q.y=.5+(q.y-.5)*.61;
    if(mode==1) q.x=1.-abs(1.-mod(.5+(q.x-.5)*1.52,2.));
    if(mode==2) q-=.22*(q-.5)*smoothstep(0.,.48,.5-r);
    if(mode==3) {
        float a=max(0.,.68-r)*(.8+sin(time)*.6+motion*2.);
        q=.5+(mat2(cos(a),-sin(a),sin(a),cos(a))*p)/vec2(1.778,1.);
    }
    if(mode==4) q.x=abs(q.x-.5);
    if(mode==5) {
        float a=abs(mod(atan(p.y,p.x)+time*.16,1.0472)-.5236);
        q=.5+vec2(cos(a),sin(a))*r*.74;
    }
    if(mode==7) q=(floor(q*vec2(112,63))+.5)/vec2(112,63);
    if(mode==8) q+=vec2(sin(q.y*20.+time*5.),cos(q.x*21.+time*8.))*(.009+.04*motion);
    vec3 rgb=camera(q);
    vec3 rainbow=.55+.45*cos(vec3(0.,2.,4.)+q.x*9.+q.y*5.+time*3.);
    if(mode==6) rgb=mix(rgb,rainbow,motion*.68);
    if(mode==9) {
        float edge=length(vec2(dFdx(rgb.g),dFdy(rgb.g)));
        rgb=rgb*.44+rainbow*(motion+.5)*min(1.,edge*14.+motion);
    }
    if(mode==10) {
        float a=texture(history,q).r,b=texture(older,q).r;
        rgb+=vec3(a,b,a)*.63-vec3(texture(luma,q).r)*.63;
    }
    color=vec4(rgb,1.);
}
