#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D InSampler;
layout(std140) uniform WisdomConfig { vec4 Lens; };
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;
void main() {
    vec2 aspect=vec2(Lens.z,1.);
    vec2 p=(texCoord-.5)*aspect;
    float r=length(p);
    float t=Lens.y;
    float f=Lens.x;
    float wave=sin(54.*r-11.*t+.9*sin(7.*t))*sin(22.*r+6.*t);
    float pressure=(.69+.14*sin(9.*t)+.19*wave)*(1.-smoothstep(.0,.56,r));
    vec2 q=p*(1.-f*pressure);
    q+=f*vec2(.012*sin(p.y*137.+t*20.),.007*cos(p.x*101.-t*17.))*smoothstep(.02,.2,r);
    vec2 uv=.5+q/aspect;
    vec2 split=f*(.007+.009*wave)*p/(r+.04)/aspect;
    vec2 lo=.5/vec2(textureSize(InSampler,0));
    vec3 rgb=vec3(texture(InSampler,clamp(uv+split,lo,1.-lo)).r,
                  texture(InSampler,clamp(uv,lo,1.-lo)).g,
                  texture(InSampler,clamp(uv-split,lo,1.-lo)).b);
    fragColor=vec4(clamp((rgb-.3)*(1.+.45*f)+.3,0.,1.),1.);
}
