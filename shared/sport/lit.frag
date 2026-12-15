#version 300 es
precision highp float;
in vec3 N,V,local;
in float depth;
uniform vec3 tint,mist;
uniform int material;
out vec4 color;

void main(){
    vec3 normal=normalize(N),viewDir=normalize(V);
    vec3 light=normalize(vec3(-.48,.78,.48));
    vec3 reflection=reflect(-viewDir,normal);
    float fresnel=pow(1.-clamp(dot(viewDir,normal),0.,1.),3.);
    float spec=max(0.,dot(normal,normalize(light+viewDir)));
    vec3 base=tint;
    float shine=.12;
    vec3 glow=vec3(0.);
    if(material==1){ // translucent-looking polished resin
        shine=.85;
        base+=.065*sin(17.*local.y+sin(local.x*6.)*3.+4.*local.z)*vec3(.55,.75,1.);
    } else if(material==2){ // pebbled leather with seams in ball space
        vec3 q=normalize(local);
        float curve=abs(abs(q.y)-.52-.23*q.x*q.x);
        float seam=min(min(abs(q.z),abs(q.x)),curve);
        base=mix(vec3(.12,.045,.036),base,smoothstep(.012,.028,seam));
        base*=.94+.06*sin(q.x*160.)*sin(q.y*160.);
        shine=.24;
    } else if(material==3){ // Little X's recessed sensory core
        vec2 q=local.xy-vec2(0.,.07);
        vec2 uv=vec2(abs(q.x*.78+q.y*.63),abs(q.x*.78-q.y*.63));
        float d=length(vec2(max(max(uv.x,uv.y)-.46,0.),min(uv.x,uv.y)));
        if(local.z>0. && d<.214){
            float a=1.-smoothstep(.158,.205,d);
            float center=exp(-length(q)*6.);
            base=mix(vec3(.22,.10,.33),vec3(.14,.02,.34),a);
            glow=vec3(.56,.18,1.)*(.32*a+1.6*center+.48*smoothstep(.11,.16,d)*a);
            glow+=vec3(1.,.88,1.)*exp(-min(abs(q.x),abs(q.y))*45.)*center;
            shine=.52;
        }
    } else if(material==4){
        shine=.88;
        glow=vec3(.36,.12,.55)*fresnel;
    } else if(material==5){
        glow=.55*tint;
    } else if(material==7){
        float stripe=abs(abs(local.y-.094)-.021);
        base=mix(vec3(.95,.025,.12),base,smoothstep(.010,.012,stripe));
        shine=.49;
    } else if(material==6){ // floor lacquer
        shine=.32;
        base*=.96+.04*sin(local.x*105.+sin(local.z*17.));
    }
    float diffuse=max(dot(normal,light),0.);
    vec3 lit=base*(vec3(.29,.26,.38)+vec3(.76,.71,.64)*diffuse+.13*normal.y);
    lit+=vec3(.22,.14,.42)*max(0.,dot(normal,normalize(vec3(.78,.25,-.65))));
    lit+=shine*(vec3(1.,.94,.85)*pow(spec,54.)+.24*pow(spec,8.));
    float strip=smoothstep(.85,.96,reflection.y+.19*reflection.x);
    lit+=shine*(strip*.36+fresnel*.76)*vec3(.63,.82,1.);
    color=vec4(mix(lit+glow,mist,smoothstep(24.,99.,depth)*.75),1.);
}
