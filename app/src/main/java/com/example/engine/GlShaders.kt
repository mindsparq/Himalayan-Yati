package com.example.engine

import android.opengl.GLES20
import android.util.Log

object GlShaders {

    private const val TAG = "GlShaders"

    // Enhanced Atmospheric Himalayan 3D World Shader:
    // - Directional alpine moonlight + crisp silhouette rim-light
    // - Volumetric-style torch / flashlight beam cone with soft warm spill halo
    // - 6 dynamic point lights (campfires, glowing ice crystals, crimson runes, waypoint, Emergency Flare!)
    // - Procedural rock strata, wind-swept snow sparkle, and glacial ice reflections
    // - Dual-layer atmospheric fog: distance blizzard haze + drifting low-lying valley/cavern mist!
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
        uniform float uMistHeight;
        uniform vec3 uMistColor;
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

            // Procedural surface grain + snow crystal sparkle
            float micro = 0.5;
            if (uDetailEnabled > 0.5 && matTag < 0.92) {
                float grain = noise3(vWorldPos * 1.45);
                micro = noise3(vWorldPos * 5.2);
                if (matTag < 0.15) {
                    float strata = sin(vWorldPos.y * 4.5 + grain * 2.5) * 0.08;
                    baseColor *= (0.82 + grain * 0.24 + micro * 0.10 + strata);
                } else if (matTag < 0.38) {
                    baseColor *= (0.91 + grain * 0.13 + micro * 0.08);
                } else if (matTag < 0.62) {
                    baseColor *= (0.86 + micro * 0.28);
                } else {
                    baseColor *= (0.85 + micro * 0.22);
                }
            }

            // Emissive surfaces (fire core, emergency flare, glowing eyes, runes, lanterns)
            if (matTag >= 0.92) {
                float pulse = 0.90 + 0.10 * sin(uTime * 5.5 + vWorldPos.x);
                vec3 em = baseColor * 1.42 * pulse * uBrightness;
                float distE = length(uCameraPos - vWorldPos);
                float fogE = clamp(exp(-pow(distE * uFogDensity * 0.48, 1.65)), 0.0, 1.0);
                gl_FragColor = vec4(mix(uFogColor, em, fogE), 1.0);
                return;
            }

            // Ambient + directional alpine moonlight
            vec3 lightDir = normalize(uDirLightDir);
            float ndotl = max(dot(N, lightDir), 0.0);
            vec3 lit = baseColor * (uAmbientColor + uDirLightColor * ndotl);

            // Glacial ice specular reflection & sparkling snow crust
            if (matTag > 0.18 && matTag < 0.65) {
                vec3 H = normalize(lightDir + V);
                float spec = pow(max(dot(N, H), 0.0), matTag > 0.4 ? 42.0 : 16.0);
                float sparkle = (matTag < 0.38 && micro > 0.78) ? 0.28 : 0.0;
                lit += uDirLightColor * (spec * (matTag > 0.4 ? 0.65 : 0.22) + sparkle * ndotl);
            }

            // Crisp alpine rim-light to separate silhouettes through snow & cave mist
            float rim = pow(1.0 - max(dot(N, V), 0.0), 2.8);
            lit += baseColor * uDirLightColor * rim * 0.28;

            // Dynamic Torch / Flashlight Spotlight + Warm Outer Halo + Atmospheric Beam Scatter
            vec3 toFrag = vWorldPos - uCameraPos;
            float camDist = length(toFrag);
            vec3 viewDir = toFrag / max(camDist, 0.001);
            vec3 camForward = normalize(uCameraDir);
            float torchScatter = 0.0;

            if (uFlashlightOn > 0.5 && uFlashlightIntensity > 0.01) {
                vec3 L = -viewDir;
                float theta = dot(viewDir, camForward);
                // Dual-cone torch beam: crisp bright inner core + soft warm wide spill halo
                float innerSpot = smoothstep(0.84, 0.96, theta);
                float outerHalo = smoothstep(0.56, 0.88, theta);
                float atten = 1.0 / (1.0 + 0.022 * camDist + 0.0042 * camDist * camDist);
                float fNdotL = max(dot(N, L), 0.26);
                vec3 coreColor = vec3(1.00, 0.97, 0.90) * 2.55 * uFlashlightIntensity;
                vec3 haloColor = vec3(0.95, 0.82, 0.64) * 0.88 * uFlashlightIntensity;
                lit += baseColor * (coreColor * innerSpot + haloColor * outerHalo) * fNdotL * atten;

                if (matTag > 0.38 && matTag < 0.65) {
                    vec3 Hf = normalize(L + V);
                    float fSpec = pow(max(dot(N, Hf), 0.0), 28.0);
                    lit += coreColor * fSpec * outerHalo * atten * 0.55;
                }
                // Volumetric torch scatter haze in snowy/misty air
                torchScatter = outerHalo * clamp(camDist / 16.0, 0.0, 1.0) * (1.0 / (1.0 + 0.06 * camDist)) * 0.16 * uFlashlightIntensity;
            }

            // Soft close-range explorer lantern fill so nearby ground & face remain readable
            float nearGlow = 1.0 / (1.0 + 0.14 * camDist + 0.042 * camDist * camDist);
            vec3 fillTint = (uFlashlightOn > 0.5) ? vec3(0.32, 0.30, 0.26) : vec3(0.22, 0.29, 0.38);
            lit += baseColor * fillTint * nearGlow;

            // Dynamic Point Lights (campfires, ice crystals, temple braziers, waypoint, Emergency Flare!)
            for (int i = 0; i < 6; i++) {
                float rad = uPointLightRadius[i];
                if (rad > 0.1) {
                    vec3 pVec = uPointLightPos[i] - vWorldPos;
                    float pDist = length(pVec);
                    if (pDist < rad) {
                        vec3 pDir = pVec / max(pDist, 0.001);
                        float pNdotL = max(dot(N, pDir), 0.20);
                        float falloff = clamp(1.0 - pDist / rad, 0.0, 1.0);
                        falloff = falloff * falloff;
                        lit += baseColor * uPointLightColor[i] * pNdotL * falloff;
                    }
                }
            }

            // Dual-Layer Atmospheric Fog:
            // Layer 1: Distance exponential blizzard / cavern fog
            float distFog = 1.0 - clamp(exp(-pow(camDist * uFogDensity, 1.42)), 0.0, 1.0);
            // Layer 2: Drifting low-lying ground mist hugging snow valleys & cave floors
            float driftWave = 0.55 + 0.45 * sin(vWorldPos.x * 0.14 + uTime * 0.55) * cos(vWorldPos.z * 0.11 - uTime * 0.38);
            float heightBand = clamp((uMistHeight - vWorldPos.y) / 3.8, 0.0, 1.0);
            float lowMist = heightBand * heightBand * clamp((camDist - 4.0) / 26.0, 0.0, 0.58) * (0.65 + 0.35 * driftWave);

            vec3 graded = lit * uBrightness + vec3(0.95, 0.90, 0.80) * torchScatter;
            // Apply drifting low ground mist first, then deep distance fog
            vec3 misted = mix(graded, uMistColor, lowMist);
            vec3 finalColor = mix(misted, uFogColor, distFog);

            // Filmic tone-curve compression for rich contrast & luminous glow
            finalColor = finalColor / (finalColor + vec3(0.66)) * 1.62;
            gl_FragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
        }
    """

    // Swirling snowstorm, cave frost crystals, campfire embers & crimson flare sparks shader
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
            gl_PointSize = clamp((aSize * uPointScale) / dist, 2.2, 32.0);
        }
    """

    const val PARTICLE_FRAGMENT_SHADER = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            vec2 c = gl_PointCoord - vec2(0.5);
            float d = length(c);
            if (d > 0.5) discard;
            float core = smoothstep(0.28, 0.0, d);
            float halo = smoothstep(0.5, 0.08, d);
            float alpha = halo * vColor.a;
            vec3 col = vColor.rgb + vec3(0.22) * core;
            gl_FragColor = vec4(clamp(col, 0.0, 1.0), alpha);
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
