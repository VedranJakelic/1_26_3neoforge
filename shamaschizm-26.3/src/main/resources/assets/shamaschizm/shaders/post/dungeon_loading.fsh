#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D SkySampler;
uniform sampler2D StarsSampler;
uniform sampler2D MaskSampler;
layout(std140) uniform LoadingConfig { vec4 Clock; };
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;
mat2 rotation(float angle) { float c=cos(angle), s=sin(angle); return mat2(c,s,-s,c); }
const vec3[] COLORS = vec3[](
    vec3(0.022087, 0.098399, 0.110818),
    vec3(0.011892, 0.095924, 0.089485),
    vec3(0.027636, 0.101689, 0.100326),
    vec3(0.046564, 0.109883, 0.114838),
    vec3(0.064901, 0.117696, 0.097189),
    vec3(0.063761, 0.086895, 0.123646),
    vec3(0.084817, 0.111994, 0.166380),
    vec3(0.097489, 0.154120, 0.091064),
    vec3(0.106152, 0.131144, 0.195191),
    vec3(0.097721, 0.110188, 0.187229),
    vec3(0.133516, 0.138278, 0.148582),
    vec3(0.070006, 0.243332, 0.235792),
    vec3(0.196766, 0.142899, 0.214696),
    vec3(0.047281, 0.315338, 0.321970),
    vec3(0.204675, 0.390010, 0.302066),
    vec3(0.080955, 0.314821, 0.661491)
);

const mat4 SCALE_TRANSLATE = mat4(
    0.5, 0.0, 0.0, 0.25,
    0.0, 0.5, 0.0, 0.25,
    0.0, 0.0, 1.0, 0.0,
    0.0, 0.0, 0.0, 1.0
);

mat4 end_portal_layer(float layer) {
    mat4 translate = mat4(
        1.0, 0.0, 0.0, 17.0 / layer,
        0.0, 1.0, 0.0, (2.0 + layer / 1.5) * ((Clock.x / 1200.0) * 1.5),
        0.0, 0.0, 1.0, 0.0,
        0.0, 0.0, 0.0, 1.0
    );

    mat2 rotate = rotation(radians((layer * layer * 4321.0 + layer * 9.0) * 2.0));

    mat2 scale = mat2((4.5 - layer / 4.0) * 2.0);

    return mat4(scale * rotate) * translate * SCALE_TRANSLATE;
}



// A small screen-space pixel label; composited after the portal mask so it stays readable.
const int LOADING_ROWS[70]=int[70](16,16,16,16,16,16,31,0,0,14,17,17,17,14,0,0,14,1,15,17,15,1,1,15,17,17,17,15,4,0,12,4,4,4,14,0,0,30,17,17,17,17,0,15,17,17,15,1,14,0,0,0,0,0,6,6,0,0,0,0,0,6,6,0,0,0,0,0,6,6);
float loadingInk(vec2 uv) {
    float pixel=0.0035;
    vec2 q=(vec2(uv.x*Clock.y,1.0-uv.y)-vec2(Clock.y*0.5-29.5*pixel,0.87))/pixel;
    ivec2 p=ivec2(floor(q));
    if(p.x<0||p.x>=59||p.y<0||p.y>=7)return 0.0;
    int column=p.x%6; if(column==5)return 0.0;
    return float((LOADING_ROWS[(p.x/6)*7+p.y]>>(4-column))&1);
}

void main() {
    vec4 projected=vec4(texCoord,0.0,1.0);
    vec3 color=texture(SkySampler,fract(texCoord)).rgb*COLORS[0];
    for(int i=0;i<15;i++) {
        vec4 uv=projected*end_portal_layer(float(i+1));
        color+=texture(StarsSampler,fract(uv.xy/uv.w)).rgb*COLORS[i];
    }
    color=clamp(color,0.0,1.0);
    vec4 ink=texture(MaskSampler,vec2(texCoord.x,1.0-texCoord.y));
    float mask=clamp(dot(ink.rgb,vec3(0.2126,0.7152,0.0722))*ink.a,0.0,1.0);
    vec3 finalColor=mix(color,vec3(1.0)-color,mask);
    float shadow=loadingInk(texCoord+vec2(-0.0035/Clock.y,0.0035));
    finalColor=mix(finalColor,vec3(0.03),shadow);
    finalColor=mix(finalColor,vec3(0.95),loadingInk(texCoord));
    fragColor=vec4(finalColor,1.0);
}

