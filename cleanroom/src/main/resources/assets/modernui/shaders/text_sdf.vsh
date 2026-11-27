#version 120
// This file is part of Modern UI.
// Copyright (C) 2024-2026 BloCamLimb.
// Licensed under LGPL-3.0-or-later.

varying vec4 v_Color;
varying vec2 v_TexCoord;
varying vec2 v_LightCoord;
varying float v_FogCoord;

void main() {
    vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ProjectionMatrix * viewPos;
    v_Color = gl_Color;
    v_TexCoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    v_LightCoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    v_FogCoord = length(viewPos.xyz);
}
