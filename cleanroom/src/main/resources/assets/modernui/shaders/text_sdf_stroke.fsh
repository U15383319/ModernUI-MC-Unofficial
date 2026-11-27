#version 120
// This file is part of Modern UI.
// Copyright (C) 2024-2026 BloCamLimb.
// Licensed under LGPL-3.0-or-later.

uniform sampler2D u_Texture;
uniform sampler2D u_Lightmap;
uniform vec2 u_TexelSize;
uniform int u_LightmapEnabled;
uniform int u_FogEnabled;

varying vec4 v_Color;
varying vec2 v_TexCoord;
varying vec2 v_LightCoord;
varying float v_FogCoord;

// 3x3 Gaussian-filtered SDF stroke matching upstream rendertype_modern_text_sdf_stroke.fsh
void main() {
    float dsum = 0.0;
    float wsum = 0.0;
    for (int i = -1; i <= 1; ++i) {
        float wi = (i == 0) ? 2.0 : 1.0;
        for (int j = -1; j <= 1; ++j) {
            float wj = (j == 0) ? 2.0 : 1.0;
            vec2 delta = vec2(float(i), float(j)) * u_TexelSize;
            float wij = wi * wj;
            vec4 samp = texture2D(u_Texture, v_TexCoord - delta);
            float d = samp.a - 127.0 / 255.0;
            dsum += wij * d;
            wsum += wij;
        }
    }
    float dist = dsum / wsum;
    dist = abs(dist + 0.15) - 0.2;
    float fw = max(fwidth(dist), 0.0001);

    vec4 color = v_Color;
    color.a *= 1.0 - clamp(dist / fw + 0.5, 0.0, 1.0);
    if (color.a < 0.01) {
        discard;
    }
    if (u_LightmapEnabled != 0) {
        color.rgb *= texture2D(u_Lightmap, v_LightCoord).rgb;
    }
    if (u_FogEnabled != 0) {
        float fogFactor = clamp((gl_Fog.end - v_FogCoord) * gl_Fog.scale, 0.0, 1.0);
        color.rgb = mix(gl_Fog.color.rgb, color.rgb, fogFactor);
    }
    gl_FragColor = color;
}
