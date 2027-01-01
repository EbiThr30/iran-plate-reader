import ai.onnxruntime.*;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Host-only counterpart of PlatrixEngine.probe(). No images or network access. */
public class PlatrixProbe {
    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        try (var env = OrtEnvironment.getEnvironment()) {
            System.out.println("Host CPU ONNX Runtime " + env.getVersion());
            probe(env, dir.resolve("plate_yolo_fallback.onnx"), 12265080,
                "a6974fcb0a79755c270d50f1ebefd4d96d765c879a29051a19aac00dfda8b5af",
                new long[]{1,3,640,640}, new long[]{1,5,8400});
            probe(env, dir.resolve("ocr_crnn.onnx"), 10452525,
                "45f8c45f29eb1ee91f6274cb8d9c328da1a2050ea7d8596bae61f4a6b9f9fb1e",
                new long[]{1,1,32,128}, new long[]{1,31,33});
        }
    }

    static void probe(OrtEnvironment env, Path file, int size, String pin,
                      long[] input, long[] expected) throws Exception {
        byte[] bytes;
        try (var stream = Files.newInputStream(file)) {
            bytes = stream.readNBytes(size + 1);
        }
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        if (bytes.length != size || !pin.equals(digest)) throw new IllegalArgumentException("Wrong model");
        var model = ByteBuffer.allocateDirect(size).put(bytes).flip();
        try (var options = new OrtSession.SessionOptions()) {
            options.setIntraOpNumThreads(2);
            int count = Math.toIntExact(Arrays.stream(input).reduce(1L, Math::multiplyExact));
            try (var session = env.createSession(model, options);
                 var tensor = OnnxTensor.createTensor(env, FloatBuffer.allocate(count), input);
                 var result = session.run(Map.of(session.getInputNames().iterator().next(), tensor))) {
                var out = (OnnxTensor)result.get(0);
                if (result.size() != 1 || !Arrays.equals(out.getInfo().getShape(), expected))
                    throw new IllegalStateException("Unexpected output shape");
                var data = out.getFloatBuffer();
                while (data.hasRemaining()) {
                    int i = data.position();
                    float v = data.get();
                    if (!Float.isFinite(v) || (expected[1] == 5 && i >= 4*8400 && (v < 0 || v >= .35f)))
                        throw new IllegalStateException("Invalid blank probe output");
                }
                System.out.println(file.getFileName() + " " + size + " " + digest + " blank OK "
                    + Arrays.toString(expected) + " license metadata " + session.getMetadata().getCustomMetadata().get("license"));
            }
        }
    }
}
