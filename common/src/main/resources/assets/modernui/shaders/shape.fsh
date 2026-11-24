// Copyright (C) 2024 BloCamLimb. All rights reserved.
// Licensed under LGPL-3.0-or-later.
#version 120

// x,y: half size, z: corner radius, w: stroke width (0 means fill)
uniform vec4 u_Shape;
// non-premultiplied color
uniform vec4 u_Color;

varying vec2 f_Position;

void main() {
    vec2 d = abs(f_Position) - u_Shape.xy + u_Shape.z;
    float dis = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - u_Shape.z;
    if (u_Shape.w > 0.0) {
        // stroke inside the bounds
        dis = abs(dis + u_Shape.w * 0.5) - u_Shape.w * 0.5;
    }
    // analytic anti-aliasing
    float aa = max(0.7 * length(vec2(dFdx(dis), dFdy(dis))), 0.0001);
    float alpha = u_Color.a * (1.0 - smoothstep(-aa, aa, dis));
    if (alpha < 0.002) {
        discard;
    }
    gl_FragColor = vec4(u_Color.rgb, alpha);
}
