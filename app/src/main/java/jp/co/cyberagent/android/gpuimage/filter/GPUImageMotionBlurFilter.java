package jp.co.cyberagent.android.gpuimage.filter;

import android.opengl.GLES20;

public class GPUImageMotionBlurFilter extends GPUImageFilter {
    public static final String MOTION_BLUR_FRAGMENT_SHADER = "" +
            "precision highp float;
" +
            "varying highp vec2 textureCoordinate;
" +
            "
" +
            "uniform sampler2D inputImageTexture;
" +
            "
" +
            "uniform highp vec2 texelStep;
" +
            "
" +
            "highp vec3 toLinear(highp vec3 c) {
" +
            "    highp vec3 lo = c / 12.92;
" +
            "    highp vec3 hi = pow((c + 0.055) / 1.055, vec3(2.4));
" +
            "    return mix(lo, hi, step(vec3(0.04045), c));
" +
            "}
" +
            "highp vec3 toSrgb(highp vec3 c) {
" +
            "    c = clamp(c, 0.0, 1.0);
" +
            "    highp vec3 lo = c * 12.92;
" +
            "    highp vec3 hi = 1.055 * pow(max(c, vec3(1e-6)), vec3(1.0 / 2.4)) - 0.055;
" +
            "    return mix(lo, hi, step(vec3(0.0031308), c));
" +
            "}
" +
            "void main()
" +
            "{
" +
            "    highp vec4 accum = vec4(0.0);
" +
            "    highp float wSum = 0.0;
" +
            "    highp float jitter = fract(sin(mod(dot(textureCoordinate * 1024.0, vec2(12.9898, 78.233)), 6.2831853)) * 43758.5453) - 0.5;
" +
            "    for (int i = -10; i <= 10; i++) {
" +
            "        highp float fi = (float(i) + jitter * 0.45) / 10.0;
" +
            "        highp float w = exp(-1.55 * fi * fi);
" +
            "        highp vec2 uv = clamp(textureCoordinate + texelStep * fi, 0.0, 1.0);
" +
            "        highp vec4 s = texture2D(inputImageTexture, uv);
" +
            "        if (s.a > 0.001) {
" +
            "            highp vec3 straight = clamp(s.rgb / s.a, 0.0, 1.0);
" +
            "            accum += vec4(toLinear(straight) * s.a, s.a) * w;
" +
            "        }
" +
            "        wSum += w;
" +
            "    }
" +
            "    highp vec4 norm = accum / max(wSum, 0.0001);
" +
            "    highp float outA = clamp(norm.a, 0.0, 1.0);
" +
            "    highp vec3 outRgb = (outA > 0.0005) ? toSrgb(norm.rgb / outA) : vec3(0.0);
" +
            "    gl_FragColor = vec4(outRgb * outA, outA);
" +
            "}
";

    private float texelStepX;
    private float texelStepY;
    private int texelStepLocation = -1;

    public GPUImageMotionBlurFilter() {
        this(0f, 0f);
    }

    public GPUImageMotionBlurFilter(float texelStepX, float texelStepY) {
        super(NO_FILTER_VERTEX_SHADER, MOTION_BLUR_FRAGMENT_SHADER);
        this.texelStepX = texelStepX;
        this.texelStepY = texelStepY;
    }

    @Override
    public void onInit() {
        super.onInit();
        texelStepLocation = GLES20.glGetUniformLocation(getProgram(), "texelStep");
    }

    @Override
    public void onInitialized() {
        super.onInitialized();
        setTexelStep(texelStepX, texelStepY);
    }

    public void setTexelStep(final float stepX, final float stepY) {
        this.texelStepX = stepX;
        this.texelStepY = stepY;
        if (isInitialized() && texelStepLocation >= 0) {
            setFloatVec2(texelStepLocation, new float[]{stepX, stepY});
        }
    }
}
