package com.example.engine

import android.opengl.GLES20
import android.util.Log

object GlShaders {

    private const val TAG = "GlShaders"

    // Main PBR-inspired 3D world shader:
    // - Directional moonlight / cold Himalayan ambient
    // - Dynamic player flashlight spotlight with smooth cone & flicker
    // - 6 dynamic point lights (campfires, cyan ice crystals, crimson runes, rescue flare)
    // - Procedural world-space surface grain & icy specular reflection (no external textures needed!)
    // - Exponential atmospheric fog + brightness grading
    const val WORLD_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform mat4 uModelMatrix;

        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor; // rgb = albedo, a = materialTag (0=rock, 0.25=snow, 0.5=ice, 0.75=wood/cloth, 1.0=emissive)

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModelMatrix) * aNormal);
            vColor = aColor;
            gl_Position = uMVPMatrix * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT_SHADER = """
        precision mediump float;

        uniform vec3 uCameraPos;
        uniform vec3 uCameraDir;
        uniform vec3 uAmbientColor;
        uniform vec3 uDirLightDir;
        uniform vec3 uDirLightColor;

        uniform float uFlashlightOn;
        uniform float uFlashlightIntensity;

        uniform vec3 uPointLightPos[6];
        uniform vec3 uPointLightColor[6];
        uniform float uPointLightRadius[6];

        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uBrightness;
        uniform float uDetailEnabled;
        uniform float uTime;

        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;

        float hash31(vec3 p) {
            p = fract(p * 0.1031);
            p += dot(p, p.yzx + 33.33);
            return fract((p.x + p.y) * p.z);
        }

        float noise3(vec3 p) {
            vec3 i = floor(p);
            vec3 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float n000 = hash31(i + vec3(0.0, 0.0, 0.0));
            float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
            float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
            float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
            float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
            float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
            float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
            float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
            float nx00 = mix(n000, n100, f.x);
            float nx10 = mix(n010, n110, f.x);
            float nx01 = mix(n001, n101, f.x);
            float nx11 = mix(n011, n111, f.x);
            return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCameraPos - vWorldPos);
            float matTag = vColor.a;
            vec3 baseColor = vColor.rgb;

            // Procedural surface grain for rock, snow, ice, fur
            if (uDetailEnabled > 0.5 && matTag < 0.92) {
                float grain = noise3(vWorldPos * 1.45);
                float micro = noise3(vWorldPos * 5.2);
                if (matTag < 0.15) {
                    // Stratified Himalayan cave rock
                    float strata = sin(vWorldPos.y * 4.5 + grain * 2.5) * 0.08;
                    baseColor *= (0.82 + grain * 0.24 + micro * 0.10 + strata);
                } else if (matTag < 0.38) {
                    // Crystalline wind-swept snow
                    baseColor *= (0.90 + grain * 0.14 + micro * 0.08);
                } else if (matTag < 0.62) {
                    // Glacial ice facets
                    baseColor *= (0.86 + micro * 0.28);
                } else {
                    // Fur / canvas / timber
                    baseColor *= (0.85 + micro * 0.22);
                }
            }

            // Emissive surfaces (fire core, glowing eyes, runes, flare)
            if (matTag >= 0.92) {
                float pulse = 0.92 + 0.08 * sin(uTime * 5.0 + vWorldPos.x);
                vec3 em = baseColor * 1.35 * pulse * uBrightness;
                float distE = length(uCameraPos - vWorldPos);
                float fogE = clamp(exp(-pow(distE * uFogDensity * 0.55, 1.7)), 0.0, 1.0);
                gl_FragColor = vec4(mix(uFogColor, em, fogE), 1.0);
                return;
            }

            // Ambient + directional moonlight
            float ndotl = max(dot(N, normalize(uDirLightDir)), 0.0);
            vec3 lit = baseColor * (uAmbientColor + uDirLightColor * ndotl);

            // Subtle ice/snow specular highlight from moonlight
            if (matTag > 0.18 && matTag < 0.65) {
                vec3 H = normalize(normalize(uDirLightDir) + V);
                float spec = pow(max(dot(N, H), 0.0), matTag > 0.4 ? 36.0 : 12.0);
                lit += uDirLightColor * spec * (matTag > 0.4 ? 0.55 : 0.18);
            }
            // Crisp alpine rim-light to separate silhouettes (hiker, Yeti, peaks, landmarks)
            float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            lit += baseColor * uDirLightColor * rim * 0.24;

            // Dynamic Player Flashlight Spotlight + subtle close-range ambient lantern spill
            vec3 toFrag = vWorldPos - uCameraPos;
            float camDist = length(toFrag);
            if (uFlashlightOn > 0.5 && uFlashlightIntensity > 0.01) {
                vec3 L = -toFrag / max(camDist, 0.001);
                float theta = dot(normalize(toFrag), normalize(uCameraDir));
                float spot = smoothstep(0.66, 0.94, theta);
                float atten = 1.0 / (1.0 + 0.025 * camDist + 0.0055 * camDist * camDist);
                float fNdotL = max(dot(N, L), 0.24);
                vec3 flashColor = vec3(0.95, 0.98, 1.0) * 2.65 * uFlashlightIntensity;
                lit += baseColor * flashColor * fNdotL * spot * atten;

                if (matTag > 0.38 && matTag < 0.65) {
                    vec3 Hf = normalize(L + V);
                    float fSpec = pow(max(dot(N, Hf), 0.0), 24.0);
                    lit += flashColor * fSpec * spot * atten * 0.45;
                }
            }
            // Soft close-range fill light around explorer so forward ground, face & nearby walls remain readable
            float nearGlow = 1.0 / (1.0 + 0.14 * camDist + 0.045 * camDist * camDist);
            lit += baseColor * vec3(0.24, 0.30, 0.38) * nearGlow;

            // Dynamic Point Lights (campfires, ice crystals, temple runes, rescue beacon)
            for (int i = 0; i < 6; i++) {
                float rad = uPointLightRadius[i];
                if (rad > 0.1) {
                    vec3 pVec = uPointLightPos[i] - vWorldPos;
                    float pDist = length(pVec);
                    if (pDist < rad) {
                        vec3 pDir = pVec / max(pDist, 0.001);
                        float pNdotL = max(dot(N, pDir), 0.16);
                        float falloff = clamp(1.0 - pDist / rad, 0.0, 1.0);
                        falloff = falloff * falloff;
                        lit += baseColor * uPointLightColor[i] * pNdotL * falloff;
                    }
                }
            }

            // Exponential atmospheric fog (balanced so forward landmarks are clearly visible)
            float fogFactor = clamp(exp(-pow(camDist * uFogDensity, 1.45)), 0.0, 1.0);

            vec3 finalColor = mix(uFogColor, lit * uBrightness, fogFactor);
            // Filmic tone-curve compression for crisp contrast & clear forward visibility
            finalColor = finalColor / (finalColor + vec3(0.68)) * 1.62;
            gl_FragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
        }
    """

    // Snowstorm, cave frost dust, campfire embers & rockfall particle shader
    const val PARTICLE_VERTEX_SHADER = """
        uniform mat4 uMVPMatrix;
        uniform float uPointScale;
        attribute vec3 aPosition;
        attribute vec4 aColor;
        attribute float aSize;
        varying vec4 vColor;

        void main() {
            vColor = aColor;
            vec4 clip = uMVPMatrix * vec4(aPosition, 1.0);
            gl_Position = clip;
            float dist = max(clip.w, 1.0);
            gl_PointSize = clamp((aSize * uPointScale) / dist, 2.0, 26.0);
        }
    """

    const val PARTICLE_FRAGMENT_SHADER = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            vec2 c = gl_PointCoord - vec2(0.5);
            float d = length(c);
            if (d > 0.5) discard;
            float alpha = smoothstep(0.5, 0.1, d) * vColor.a;
            gl_FragColor = vec4(vColor.rgb, alpha);
        }
    """

    fun compileProgram(vertexSource: String, fragmentSource: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vShader)
        GLES20.glAttachShader(program, fShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            return 0
        }
        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}
