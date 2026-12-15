#version 300 es
precision highp float;
in vec2 uv;
uniform vec3 zenith,horizon;
out vec4 color;
void main(){
    vec3 sky=mix(horizon,zenith,smoothstep(.22,1.,uv.y));
    vec2 q=(uv-vec2(.74,.68))*vec2(1.778,1.);
    sky+=vec3(.38,.22,.27)*exp(-4.5*length(q));
    vec2 cell=uv*vec2(126.,71.);
    float seed=fract(52.982*fract(dot(floor(cell),vec2(.06711,.00584))));
    float spark=1.-smoothstep(.015,.12,length(fract(cell)-.5));
    sky+=spark*step(.94,seed)*max(0.,.8-zenith.g)*uv.y;
    color=vec4(sky,1.);
}
