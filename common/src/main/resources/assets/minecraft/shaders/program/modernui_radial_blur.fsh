// Copyright (C) 2024 BloCamLimb. All rights reserved.
// Licensed under LGPL-3.0-or-later.
#version 120

uniform sampler2D DiffuseSampler;

varying vec2 texCoord;

void main() {
    vec4 blur = vec4(0.0);

    vec2 uv = texCoord - 0.5;
    for (float r = 0.0; r < 10.0; r += 1.0) {
        blur += texture2D(DiffuseSampler, uv * (0.9 + 0.011 * r) + 0.5);
    }

    gl_FragColor = vec4(blur.rgb / 10.0, 1.0);
}
