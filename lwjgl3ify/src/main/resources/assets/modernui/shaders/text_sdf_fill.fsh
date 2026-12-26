#version 120
// This file is part of Modern UI.
// Copyright (C) 2024-2026 BloCamLimb.
// Licensed under LGPL-3.0-or-later.

uniform sampler2D u_Texture;
uniform sampler2D u_Lightmap;
uniform int u_LightmapEnabled;
uniform int u_FogEnabled;

varying vec4 v_Color;
varying vec2 v_TexCoord;
varying vec2 v_LightCoord;
varying float v_FogCoord;

void main() {
    // must be BILINEAR sampling on A8/R8-swizzled glyph atlas
    vec4 texColor = texture2D(u_Texture, v_TexCoord);

    // apply pseudo-distance field (matching upstream ModernUI-MC)
    float dist = texColor.a - 127.0 / 255.0 + 0.04;
    float fw = max(fwidth(dist), 0.0001);

    // Minecraft uses non-premultiplied alpha blending
    float alpha = clamp(dist / fw + 0.5, 0.0, 1.0);

    vec4 color = vec4(v_Color.rgb, v_Color.a * alpha);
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
