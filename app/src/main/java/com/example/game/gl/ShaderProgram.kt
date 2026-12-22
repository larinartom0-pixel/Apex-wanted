package com.example.game.gl

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSrc: String, fragmentSrc: String) {
    val id: Int

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc)
        id = GLES30.glCreateProgram()
        GLES30.glAttachShader(id, vs)
        GLES30.glAttachShader(id, fs)
        GLES30.glLinkProgram(id)
        val status = IntArray(1)
        GLES30.glGetProgramiv(id, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(id)
            Log.e("ShaderProgram", "Link failed: $log")
            throw RuntimeException("Shader link error: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
    }

    fun use() = GLES30.glUseProgram(id)

    fun loc(name: String): Int = GLES30.glGetUniformLocation(id, name)

    fun release() = GLES30.glDeleteProgram(id)

    private fun compile(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            Log.e("ShaderProgram", "Compile failed: $log")
            throw RuntimeException("Shader compile error: $log")
        }
        return shader
    }
}

object Shaders {

    const val SKY_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        uniform mat4 uViewProj;
        out vec3 vDir;
        void main() {
            vDir = aPos;
            gl_Position = uViewProj * vec4(aPos, 1.0);
        }
    """

    const val SKY_FRAG = """#version 300 es
        precision highp float;
        in vec3 vDir;
        uniform vec3 uSunDir;
        out vec4 fragColor;
        void main() {
            vec3 d = normalize(vDir);
            float h = clamp(d.y, 0.0, 1.0);
            // Iconic Most Wanted autumn golden-hour gradient
            vec3 horizon = vec3(0.95, 0.72, 0.42);
            vec3 midSky  = vec3(0.68, 0.50, 0.36);
            vec3 zenith  = vec3(0.18, 0.24, 0.35);
            vec3 col = mix(horizon, midSky, smoothstep(0.0, 0.22, h));
            col = mix(col, zenith, smoothstep(0.18, 0.78, h));

            // Below horizon warm haze
            if (d.y < 0.0) {
                col = mix(horizon, vec3(0.32, 0.24, 0.16), smoothstep(0.0, -0.25, d.y));
            }

            // Golden sun disc + Mie atmospheric halo
            float sunDot = max(dot(d, normalize(uSunDir)), 0.0);
            col += vec3(1.0, 0.68, 0.30) * pow(sunDot, 12.0) * 0.45;
            col += vec3(1.0, 0.86, 0.55) * pow(sunDot, 120.0) * 0.90;
            col += vec3(1.0, 0.96, 0.86) * smoothstep(0.9965, 0.9990, sunDot) * 1.6;

            // Subtle atmospheric warm cloud bands
            float cloudBand = smoothstep(0.06, 0.28, h) * smoothstep(0.55, 0.18, h);
            float wave = sin(d.x * 7.5 + d.z * 3.1) * 0.5 + sin(d.z * 11.2 - d.x * 4.7) * 0.35 + 0.5;
            float clouds = smoothstep(0.52, 0.95, wave) * cloudBand * 0.18;
            col = mix(col, vec3(0.98, 0.82, 0.58), clouds);

            fragColor = vec4(col, 1.0);
        }
    """

    const val WORLD_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uModel;
        uniform mat4 uViewProj;
        uniform mat3 uNormalMat;

        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;

        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(uNormalMat * aNormal);
            vUv = aUv;
            gl_Position = uViewProj * wp;
        }
    """

    const val WORLD_FRAG = """#version 300 es
        precision highp float;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;

        uniform sampler2D uTex;
        uniform vec3 uTint;
        uniform vec2 uUvScale;
        uniform vec3 uSunDir;
        uniform vec3 uCamPos;
        uniform float uSpecStrength;
        uniform float uSpecPower;
        uniform float uEmissive;
        uniform vec3 uFogColor;
        uniform float uFogDensity;

        out vec4 fragColor;

        void main() {
            vec3 texCol = texture(uTex, vUv * uUvScale).rgb;
            vec3 albedo = texCol * uTint;

            vec3 n = normalize(vNormal);
            vec3 l = normalize(uSunDir);
            vec3 v = normalize(uCamPos - vWorldPos);
            vec3 h = normalize(l + v);

            // Golden sun + cool sky/warm ground hemisphere ambient
            float ndl = max(dot(n, l), 0.0);
            float hemi = n.y * 0.5 + 0.5;
            vec3 ambient = mix(vec3(0.24, 0.19, 0.14), vec3(0.46, 0.42, 0.39), hemi);
            vec3 sunLight = vec3(1.18, 0.90, 0.62) * ndl;
            // Subtle warm fill opposite sun for crisp shadowed building faces
            float backFill = max(dot(n, normalize(vec3(-l.x, 0.35, -l.z))), 0.0) * 0.22;
            vec3 fillLight = vec3(0.55, 0.62, 0.78) * backFill;

            float spec = pow(max(dot(n, h), 0.0001), uSpecPower) * uSpecStrength * ndl;
            vec3 specCol = vec3(1.0, 0.85, 0.58) * spec;

            vec3 lit = albedo * (ambient + sunLight + fillLight) + specCol;
            lit = mix(lit, albedo * 1.35, uEmissive);

            // Exponential squared golden fog
            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.65));
            fog = clamp(fog, 0.0, 1.0);

            vec3 finalCol = mix(lit, uFogColor, fog);
            // Warm subtle filmic shoulder
            finalCol = finalCol / (finalCol + vec3(0.18)) * 1.15;
            fragColor = vec4(finalCol, 1.0);
        }
    """

    const val CAR_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uModel;
        uniform mat4 uViewProj;
        uniform mat3 uNormalMat;

        out vec3 vLocalPos;
        out vec3 vWorldPos;
        out vec3 vNormal;
        out vec2 vUv;

        void main() {
            vLocalPos = aPos;
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = normalize(uNormalMat * aNormal);
            vUv = aUv;
            gl_Position = uViewProj * wp;
        }
    """

    const val CAR_FRAG = """#version 300 es
        precision highp float;
        in vec3 vLocalPos;
        in vec3 vWorldPos;
        in vec3 vNormal;
        in vec2 vUv;

        uniform vec3 uBaseColor;
        uniform vec3 uAccentColor;
        uniform float uMetallic;
        uniform float uRoughness;
        uniform int uLiveryMode; // 0=none, 1=stripes, 2=most_wanted side slash, 3=apex diagonal
        uniform float uEmissive;
        uniform vec3 uEmissiveColor;
        uniform float uAlpha;
        uniform vec3 uSunDir;
        uniform vec3 uCamPos;
        uniform vec3 uFogColor;
        uniform float uFogDensity;

        out vec4 fragColor;

        void main() {
            vec3 n = normalize(vNormal);
            vec3 v = normalize(uCamPos - vWorldPos);
            vec3 l = normalize(uSunDir);

            vec3 paint = uBaseColor;
            // Procedural crisp livery graphics in car object space (x=side, y=up, z=forward)
            if (uLiveryMode == 1) {
                // Classic dual racing stripes along hood, roof, trunk
                float ax = abs(vLocalPos.x);
                if (vLocalPos.y > 0.36 && n.y > 0.25 && ax > 0.05 && ax < 0.27) {
                    paint = uAccentColor;
                }
            } else if (uLiveryMode == 2) {
                // Iconic Most Wanted inspired sweeping side & hood accent
                float ax = abs(vLocalPos.x);
                float sideMask = smoothstep(0.65, 0.72, ax) * step(0.18, vLocalPos.y) * step(vLocalPos.y, 0.76);
                float slash = step(-1.25, vLocalPos.z + (vLocalPos.y - 0.42) * 2.2) *
                              step(vLocalPos.z - (vLocalPos.y - 0.42) * 1.6, 1.35);
                float stripeA = smoothstep(0.02, 0.06, abs(vLocalPos.z - (vLocalPos.y - 0.42) * 1.8));
                float hoodTri = step(0.50, vLocalPos.z) * step(abs(vLocalPos.x), (2.25 - vLocalPos.z) * 0.36) * step(0.35, n.y);
                float hoodCut = step(abs(vLocalPos.x), (2.10 - vLocalPos.z) * 0.14);
                if ((sideMask > 0.5 && slash > 0.5 && stripeA > 0.5) || (hoodTri > 0.5 && hoodCut < 0.5)) {
                    paint = uAccentColor;
                }
            } else if (uLiveryMode == 3) {
                // Apex diagonal aero graphic
                float diag = vLocalPos.z + abs(vLocalPos.x) * 1.35;
                if (diag > -0.35 && diag < 0.35 && vLocalPos.y > 0.22) {
                    paint = uAccentColor;
                }
                if (abs(vLocalPos.x) < 0.12 && vLocalPos.y > 0.45 && n.y > 0.35) {
                    paint = uAccentColor;
                }
            }

            if (uEmissive > 0.5) {
                float dist = length(uCamPos - vWorldPos);
                float fog = clamp(1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.65)), 0.0, 0.85);
                vec3 em = mix(uEmissiveColor * uEmissive, uFogColor, fog);
                fragColor = vec4(em, uAlpha);
                return;
            }

            // Dual-lobe specular + Fresnel fake cubemap sky/horizon reflection
            vec3 h = normalize(l + v);
            float ndl = max(dot(n, l), 0.0);
            float ndv = max(dot(n, v), 0.0);
            float fresnel = pow(max(1.0 - ndv, 0.0001), 3.6);

            vec3 reflDir = reflect(-v, n);
            float rh = clamp(reflDir.y, -1.0, 1.0);
            vec3 envGround = vec3(0.18, 0.14, 0.11);
            vec3 envHorizon = vec3(1.05, 0.78, 0.45);
            vec3 envSky = vec3(0.26, 0.38, 0.58);
            vec3 envCol = rh < 0.0
                ? mix(envHorizon * 0.7, envGround, clamp(-rh * 3.0, 0.0, 1.0))
                : mix(envHorizon, envSky, smoothstep(0.0, 0.65, rh));
            // Reflected sun highlight band on roof/doors
            float envSun = pow(max(dot(reflDir, l), 0.0001), mix(18.0, 96.0, 1.0 - uRoughness));
            envCol += vec3(1.4, 1.1, 0.75) * envSun * (0.4 + 0.6 * uMetallic);

            float hemi = n.y * 0.5 + 0.5;
            vec3 ambient = mix(vec3(0.22, 0.18, 0.15), vec3(0.45, 0.42, 0.40), hemi);
            vec3 diffuse = paint * (ambient + vec3(1.12, 0.88, 0.60) * ndl) * (1.0 - uMetallic * 0.52);

            float baseSpecPow = mix(90.0, 14.0, uRoughness);
            float baseSpec = pow(max(dot(n, h), 0.0001), baseSpecPow) * ndl * (0.45 + 0.85 * uMetallic);
            float coatSpec = pow(max(dot(n, h), 0.0001), 160.0) * ndl * mix(0.85, 0.12, uRoughness * 0.7);

            float reflStrength = mix(0.12, 0.72, uMetallic) + fresnel * mix(0.55, 0.18, uRoughness);
            vec3 reflMix = envCol * reflStrength * mix(vec3(1.0), paint * 1.15 + vec3(0.15), uMetallic * 0.65);

            vec3 col = diffuse + reflMix + vec3(1.0, 0.90, 0.70) * (baseSpec + coatSpec);

            float dist = length(uCamPos - vWorldPos);
            float fog = clamp(1.0 - exp(-pow(max(dist * uFogDensity, 0.0001), 1.65)), 0.0, 1.0);
            col = mix(col, uFogColor, fog);
            col = col / (col + vec3(0.20)) * 1.18;

            fragColor = vec4(col, uAlpha);
        }
    """

    const val FX_VERT = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 2) in vec2 aUv;
        uniform mat4 uModel;
        uniform mat4 uViewProj;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uViewProj * uModel * vec4(aPos, 1.0);
        }
    """

    const val FX_FRAG = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform vec4 uColor;
        uniform float uUseTex;
        out vec4 fragColor;
        void main() {
            float a = uUseTex > 0.5 ? texture(uTex, vUv).a : 1.0;
            vec4 col = vec4(uColor.rgb, uColor.a * a);
            if (col.a < 0.01) discard;
            fragColor = col;
        }
    """
}
