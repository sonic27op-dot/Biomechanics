package com.example.engine

object GlShaders {
    const val BONE_VERTEX_SHADER = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        void main() {
            vec4 worldPos = uModel * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    /**
     * Medical CT Bone shader (warm matte ivory #EAE2D0):
     * - ACES Filmic tone mapping + sRGB gamma encoding
     * - 3-point studio lighting + low-intensity warm/dark HemisphereLight (#FFF8EE / #1C1914)
     * - Double-sided normals (gl_FrontFacing) for thin iliac wing / pelvic floor CT meshes
     * - Subtle clearcoat (0.08, roughness 0.60) + crisp silhouette rim on pure black #000000
     * - 22% translucent Teal Ghost (#4ECDC4) mode for Pathokinematics
     */
    const val BONE_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec3 uBaseColor;
        uniform vec3 uCameraPos;
        uniform float uAlpha;
        uniform float uIsGhost;
        varying vec3 vWorldPos;
        varying vec3 vNormal;

        vec3 acesToneMap(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 N = normalize(vNormal);
            if (!gl_FrontFacing) N = -N;
            vec3 V = normalize(uCameraPos - vWorldPos);

            // Soft 3-point studio lighting
            vec3 L_key  = normalize(vec3(1.9, 3.3, 2.6));   // Front-top-right warm ivory key
            vec3 L_fill = normalize(vec3(-2.5, 1.2, 1.6));  // Front-left cool subtle fill
            vec3 L_rim  = normalize(vec3(0.0, 2.2, -3.0));  // Back-top crisp silhouette rim

            float dKey  = max(dot(N, L_key), 0.0);
            float dFill = max(dot(N, L_fill), 0.0);
            float dRim  = max(dot(N, L_rim), 0.0);
            float rimFresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 3.0);

            if (uIsGhost > 0.5) {
                float ghostAlpha = clamp(0.16 + rimFresnel * 0.42, 0.0, 0.58) * uAlpha;
                vec3 ghostCol = uBaseColor * (0.58 + dKey * 0.48) + vec3(0.31, 0.85, 0.81) * rimFresnel * 0.55;
                gl_FragColor = vec4(ghostCol, ghostAlpha);
                return;
            }

            // Convert sRGB base color to linear space
            vec3 albedo = pow(max(uBaseColor, vec3(0.0001)), vec3(2.2));

            // HemisphereLight (#FFF8EE sky, #1C1914 ground, 0.55 intensity)
            float hemi = N.y * 0.5 + 0.5;
            vec3 hemiSky = pow(vec3(1.0, 0.973, 0.933), vec3(2.2));
            vec3 hemiGround = pow(vec3(0.110, 0.098, 0.078), vec3(2.2));
            vec3 ambient = albedo * mix(hemiGround, hemiSky, hemi) * 0.55;

            // Diffuse lighting
            vec3 keyCol  = albedo * vec3(1.06, 1.00, 0.91) * dKey * 1.15;
            vec3 fillCol = albedo * vec3(0.76, 0.84, 0.96) * dFill * 0.34;
            vec3 backCol = albedo * vec3(1.02, 0.96, 0.84) * dRim * 0.42;

            // Matte bone base roughness (~0.48) + subtle clearcoat (~0.08, roughness ~0.60)
            vec3 H_key = normalize(L_key + V);
            vec3 H_rim = normalize(L_rim + V);
            float baseSpec = pow(max(dot(N, H_key), 0.0001), 26.0) * 0.14;
            float clearcoat = pow(max(dot(N, H_key), 0.0001), 12.0) * 0.08;
            float rimSpec = pow(max(dot(N, H_rim), 0.0001), 18.0) * 0.12;

            // Warm subtle rim separation against pure black #000000
            vec3 rimEdge = vec3(0.92, 0.86, 0.72) * rimFresnel * 0.24;

            vec3 linearColor = ambient + keyCol + fillCol + backCol + rimEdge + vec3(baseSpec + clearcoat + rimSpec);
            // ACESFilmic exposure 1.12 -> sRGB
            vec3 mapped = acesToneMap(linearColor * 1.12);
            vec3 srgb = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));
            gl_FragColor = vec4(srgb, uAlpha);
        }
    """

    const val MUSCLE_VERTEX_SHADER = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aUv;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vUv;
        void main() {
            vec4 worldPos = uModel * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vUv = aUv;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    /**
     * Organic Myofascial Muscle shader:
     * - ACES Filmic tone mapping + sRGB encoding
     * - Subtle striated bump/roughness modulation (UV striations for procedural meshes,
     *   world-space vertical myofascial striations for imported BodyParts3D .glb meshes)
     * - Clearcoat sheen (0.22, roughness 0.45) for realistic moist fascia look
     * - Double-sided normal handling + HemisphereLight keeping crevices crisp
     */
    const val MUSCLE_FRAGMENT_SHADER = """
        precision mediump float;
        uniform vec3 uBaseColor;
        uniform vec3 uCameraPos;
        uniform float uAlpha;
        uniform float uPennateMode;
        uniform float uHasTendonEnds;
        uniform float uSelectedGlow;
        uniform float uUseWorldStria;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec2 vUv;

        vec3 acesToneMap(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 N = normalize(vNormal);
            if (!gl_FrontFacing) N = -N;
            vec3 V = normalize(uCameraPos - vWorldPos);

            float stria = 1.0;
            float micro = 1.0;
            float bump = 0.0;
            float tendonFactor = 0.0;

            if (uUseWorldStria > 0.5) {
                // World-space myofascial striation for raw BodyParts3D meshes lacking UVs
                float fiberA = sin((vWorldPos.x * 165.0 + vWorldPos.z * 110.0) + sin(vWorldPos.y * 28.0) * 1.4);
                float fiberB = sin((vWorldPos.x * 320.0 - vWorldPos.z * 210.0) + vWorldPos.y * 18.0);
                stria = 0.90 + 0.10 * fiberA;
                micro = 0.96 + 0.04 * fiberB;
                bump = fiberA * 0.055;
            } else {
                float u = vUv.x;
                float v = vUv.y;
                float fiberCoord = u * 36.0;
                if (uPennateMode > 0.5) {
                    float seam = abs(fract(u * 2.0) - 0.5) * 2.0;
                    fiberCoord = (v * 26.0 - seam * 10.0);
                }
                float fWave = sin(fiberCoord * 6.28318);
                stria = 0.88 + 0.12 * fWave;
                micro = 0.96 + 0.04 * sin(fiberCoord * 18.8495 + v * 12.0);
                bump = fWave * 0.06;

                if (uHasTendonEnds > 0.5) {
                    float tStart = smoothstep(0.16, 0.01, v);
                    float tEnd = smoothstep(0.84, 1.0, v);
                    tendonFactor = max(tStart, tEnd);
                }
            }

            // Perturb normal slightly for organic striated bump shading
            vec3 tangentHint = normalize(cross(vec3(0.0, 1.0, 0.0), N) + vec3(0.001, 0.0, 0.001));
            vec3 Nb = normalize(N + tangentHint * bump);

            vec3 tendonColor = vec3(0.91, 0.87, 0.78);
            vec3 rawColor = mix(uBaseColor * stria * micro, tendonColor, tendonFactor * 0.82);

            if (uUseWorldStria < 0.5 && uPennateMode > 0.5) {
                float raphe = smoothstep(0.06, 0.0, abs(sin(vUv.x * 3.14159)));
                rawColor = mix(rawColor, tendonColor * 0.92, raphe * 0.55 * (1.0 - tendonFactor));
            }

            vec3 albedo = pow(clamp(rawColor, 0.0001, 1.0), vec3(2.2));

            // HemisphereLight (#FFF8EE sky, #1C1914 ground, 0.55 intensity)
            float hemi = Nb.y * 0.5 + 0.5;
            vec3 hemiSky = pow(vec3(1.0, 0.973, 0.933), vec3(2.2));
            vec3 hemiGround = pow(vec3(0.110, 0.098, 0.078), vec3(2.2));
            vec3 ambient = albedo * mix(hemiGround, hemiSky, hemi) * 0.52;

            // Soft 3-point studio lighting
            vec3 L_key  = normalize(vec3(1.9, 3.2, 2.5));
            vec3 L_fill = normalize(vec3(-2.4, 1.1, 1.5));
            vec3 L_rim  = normalize(vec3(0.0, 1.8, -2.8));

            float dKey  = max(dot(Nb, L_key), 0.0);
            float dFill = max(dot(Nb, L_fill), 0.0);
            float dRim  = max(dot(Nb, L_rim), 0.0);

            vec3 keyCol  = albedo * vec3(1.05, 0.99, 0.92) * dKey * 1.18;
            vec3 fillCol = albedo * vec3(0.76, 0.84, 0.95) * dFill * 0.32;
            vec3 backCol = albedo * vec3(1.04, 0.88, 0.78) * dRim * 0.36;

            // Myofascial roughness (~0.55) + clearcoat sheen (0.22, roughness 0.45)
            vec3 H_key = normalize(L_key + V);
            float specBase = pow(max(dot(Nb, H_key), 0.0001), 18.0) * 0.14 * stria;
            float clearcoat = pow(max(dot(Nb, H_key), 0.0001), 34.0) * 0.22;
            float rimFresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.0001), 2.6);
            vec3 rimGlow = albedo * rimFresnel * (0.34 + uSelectedGlow * 0.85);

            vec3 linearColor = ambient + keyCol + fillCol + backCol + rimGlow + vec3(specBase + clearcoat);
            vec3 mapped = acesToneMap(linearColor * 1.12);
            vec3 srgb = pow(max(mapped, vec3(0.0001)), vec3(1.0 / 2.2));
            gl_FragColor = vec4(srgb, uAlpha);
        }
    """
}
