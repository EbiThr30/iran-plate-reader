import ai.onnxruntime.NodeInfo;
import ai.onnxruntime.OnnxJavaType;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;

import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Owner-opt-in JVM/CPU compatibility test for the exact pinned local model; not Android. */
public final class PinnedModelJvmProbe {
    private static final String PIN = "548116b7b15a22574fba3598018b9547dd20af95bfb0a622d1843d462a3ba6bd";
    private static final int MAX_MODEL_BYTES = 16_000_000;
    private static final long[] INPUT_SHAPE = {1, 3, 640, 640};
    private static final long[] OUTPUT_SHAPE = {1, 45, 8400};
    private static final float THRESHOLD = 0.45f;
    private static final Pattern MANIFEST_CLASS = Pattern.compile("  (\\d+): \"([A-Za-z0-9]+)\"");
    private static final Pattern METADATA_CLASS = Pattern.compile("(\\d+)\\s*:\\s*(['\"])([A-Za-z0-9]+)\\2");

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static byte[] readPinnedModel(Path path) throws Exception {
        require(Files.isRegularFile(path), "Missing owner-supplied local model");
        byte[] bytes;
        try (InputStream input = Files.newInputStream(path)) {
            bytes = input.readNBytes(MAX_MODEL_BYTES + 1);
        }
        require(bytes.length > 0 && bytes.length <= MAX_MODEL_BYTES, "Empty or oversized model");
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        require(PIN.equals(digest), "Model SHA-256 mismatch before loading ONNX Runtime");
        return bytes;
    }

    // Parse only the repository's labels-only YAML subset; never load dataset paths.
    private static List<String> manifestNames(Path path) throws Exception {
        require(Files.isRegularFile(path) && Files.size(path) <= 4096, "Missing or oversized labels manifest");
        List<String> lines = Files.readAllLines(path);
        require(lines.contains("# SHA-256: " + PIN), "Labels manifest SHA pin mismatch");
        List<String> body = lines.stream().filter(line -> !line.isBlank() && !line.startsWith("#")).toList();
        require(body.size() == 43 && body.get(0).equals("nc: 41") && body.get(1).equals("names:"),
                "Invalid labels manifest structure");
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 41; i++) {
            Matcher match = MANIFEST_CLASS.matcher(body.get(i + 2));
            require(match.matches() && Integer.parseInt(match.group(1)) == i, "Invalid labels manifest class at " + i);
            names.add(match.group(2));
        }
        require(names.get(0).equals("plate") && new HashSet<>(names).size() == 41,
                "Invalid or duplicate labels manifest classes");
        return names;
    }

    private static void verifyMetadata(String metadata, List<String> expected) {
        require(metadata != null && metadata.startsWith("{") && metadata.endsWith("}"),
                "Missing or malformed embedded model names metadata");
        Map<Integer, String> actual = new HashMap<>();
        for (String token : metadata.substring(1, metadata.length() - 1).split(",", -1)) {
            Matcher match = METADATA_CLASS.matcher(token.strip());
            require(match.matches(), "Invalid embedded model class entry");
            int id = Integer.parseInt(match.group(1));
            require(actual.putIfAbsent(id, match.group(3)) == null, "Duplicate embedded model class ID");
        }
        require(actual.size() == expected.size(), "Embedded model class count mismatch");
        for (int i = 0; i < expected.size(); i++) {
            require(expected.get(i).equals(actual.get(i)), "Embedded model/manifest class mismatch at " + i);
        }
    }

    private static void verifyTensor(Map<String, NodeInfo> info, String name, long[] shape) {
        require(info.keySet().equals(Set.of(name)), "Unexpected model node names: " + info.keySet());
        require(info.get(name).getInfo() instanceof TensorInfo, "Expected a tensor for " + name);
        TensorInfo tensor = (TensorInfo) info.get(name).getInfo();
        require(tensor.type == OnnxJavaType.FLOAT && Arrays.equals(tensor.getShape(), shape),
                "Unexpected dtype/shape for " + name);
    }

    private static void blankFrame(OrtEnvironment environment, OrtSession session, String label, float value)
            throws Exception {
        float[] pixels = new float[3 * 640 * 640];
        Arrays.fill(pixels, value);
        long start = System.nanoTime();
        try (OnnxTensor input = OnnxTensor.createTensor(environment, FloatBuffer.wrap(pixels), INPUT_SHAPE);
             OrtSession.Result result = session.run(Map.of("images", input))) {
            require(result.size() == 1, "Unexpected runtime output count");
            OnnxValue extracted = result.get("output0").orElseThrow();
            require(extracted instanceof OnnxTensor, "Expected runtime output tensor");
            OnnxTensor tensor = (OnnxTensor) extracted;
            require(tensor.getInfo().type == OnnxJavaType.FLOAT && Arrays.equals(tensor.getInfo().getShape(), OUTPUT_SHAPE),
                    "Unexpected runtime output dtype/shape");
            Object output = tensor.getValue();
            require(output instanceof float[][][], "Expected Java float32 [batch][channel][anchor] output");
            float[][][] values = (float[][][]) output;
            require(values.length == 1 && values[0].length == 45, "Invalid runtime output batch/channel count");
            float maxScore = -Float.MAX_VALUE;
            boolean[] above = new boolean[8400];
            for (int channel = 0; channel < 45; channel++) {
                require(values[0][channel].length == 8400, "Invalid runtime anchor count");
                for (int anchor = 0; anchor < 8400; anchor++) {
                    float scalar = values[0][channel][anchor];
                    require(Float.isFinite(scalar), "Non-finite model output");
                    if (channel >= 4) {
                        maxScore = Math.max(maxScore, scalar);
                        if (scalar >= THRESHOLD) above[anchor] = true;
                    }
                }
            }
            int thresholdAnchors = 0;
            for (boolean detected : above) if (detected) thresholdAnchors++;
            require(thresholdAnchors == 0, "Blank " + label + " frame produced threshold detections");
            double elapsedMs = (System.nanoTime() - start) / 1e6;
            System.out.printf(Locale.ROOT, "%s: finite float32 [1,45,8400]; threshold anchors=%d; max score=%.8g; host %.1f ms%n",
                    label, thresholdAnchors, maxScore, elapsedMs);
        }
    }

    public static void main(String[] args) throws Exception {
        require(args.length == 2, "Usage: java --class-path <local-onnxruntime-jar> tools/PinnedModelJvmProbe.java <local-model> <labels-manifest>");
        for (String marker : List.of("CI", "GITHUB_ACTIONS", "GITHUB_RUN_ID", "GITLAB_CI", "JENKINS_URL",
                "TF_BUILD", "BUILD_BUILDID", "TEAMCITY_VERSION", "CIRCLECI")) {
            require(System.getenv(marker) == null, "Owner-local model probe must not run in CI");
        }
        byte[] model = readPinnedModel(Path.of(args[0]));
        List<String> names = manifestNames(Path.of(args[1]));
        try (OrtEnvironment environment = OrtEnvironment.getEnvironment();
             OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            environment.setTelemetry(false);
            String runtimeVersion = environment.getVersion();
            require(Set.of("1.32.0", "1.22.0").contains(runtimeVersion),
                    "Use one of the tested official ONNX Runtime Java versions: 1.32.0 or 1.22.0");
            options.addCPU(true);
            options.setIntraOpNumThreads(2);
            try (OrtSession session = environment.createSession(model, options)) {
                require(session.getNumInputs() == 1 && session.getNumOutputs() == 1, "Unexpected model node count");
                verifyTensor(session.getInputInfo(), "images", INPUT_SHAPE);
                verifyTensor(session.getOutputInfo(), "output0", OUTPUT_SHAPE);
                verifyMetadata(session.getMetadata().getCustomMetadata().get("names"), names);
                System.out.printf("Pinned SHA-256 verified (%d bytes); ONNX Runtime Java/native %s CPU; Java %s%n",
                        model.length, runtimeVersion, System.getProperty("java.version"));
                System.out.println("Input images float32 [1,3,640,640]; output output0 float32 [1,45,8400]; all 41 embedded class IDs/names match the labels-only manifest.");
                blankFrame(environment, session, "black", 0f);
                blankFrame(environment, session, "gray", 114f / 255f);
                blankFrame(environment, session, "white", 1f);
            }
        }
        System.out.println("PASS: JVM/native CPU model compatibility only; Android device and real OCR accuracy remain unmeasured by this probe.");
    }
}
