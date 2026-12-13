package ro.unibuc.essenza.scan.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.scan.domain.ImageFormat;

/**
 * Server-side checks of an uploaded photo before it reaches S3 (design report, Table 3.6, "Validarea fișierelor"):
 * real type from the magic bytes, size, and dimensions read from the header without decoding the pixels.
 * The resolution threshold (480 px) is a quality verdict and stays in scan-processor.
 */
@Component
public class PhotoValidator {

    public static final long MAX_BYTES = 8L * 1024 * 1024;
    /** Upper bound per side, against decompression bombs; the web app sends at most 1280 px. */
    public static final int MAX_SIDE = 10_000;

    public record ValidPhoto(ImageFormat format, int width, int height) {
    }

    public ValidPhoto validate(byte[] content) {
        if (content == null || content.length == 0) {
            throw invalid("EMPTY_PHOTO", "Fișierul trimis este gol.");
        }
        if (content.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "PHOTO_TOO_LARGE",
                    "Poza depășește 8 MB.");
        }
        ImageFormat format = detectFormat(content);
        if (format == null) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_PHOTO",
                    "Sunt acceptate doar poze JPEG, PNG sau WebP.");
        }
        int[] size = format == ImageFormat.WEBP ? webpSize(content) : imageIoSize(content);
        if (size == null || size[0] <= 0 || size[1] <= 0) {
            throw invalid("UNREADABLE_PHOTO", "Poza nu poate fi citită.");
        }
        if (size[0] > MAX_SIDE || size[1] > MAX_SIDE) {
            throw invalid("PHOTO_DIMENSIONS", "Poza are dimensiuni prea mari.");
        }
        return new ValidPhoto(format, size[0], size[1]);
    }

    static ImageFormat detectFormat(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return ImageFormat.JPEG;
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return ImageFormat.PNG;
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return ImageFormat.WEBP;
        }
        return null;
    }

    private static int[] imageIoSize(byte[] content) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                return new int[] {reader.getWidth(0), reader.getHeight(0)};
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    // ImageIO has no WebP reader; the size is in the first chunk header (VP8, VP8L or VP8X).
    static int[] webpSize(byte[] b) {
        if (b.length < 30) {
            return null;
        }
        String chunk = new String(b, 12, 4, java.nio.charset.StandardCharsets.US_ASCII);
        return switch (chunk) {
            case "VP8 " -> {
                // Key frame start code 9d 01 2a, then 14-bit width and height.
                if ((b[23] & 0xFF) != 0x9D || (b[24] & 0xFF) != 0x01 || (b[25] & 0xFF) != 0x2A) {
                    yield null;
                }
                yield new int[] {le16(b, 26) & 0x3FFF, le16(b, 28) & 0x3FFF};
            }
            case "VP8L" -> {
                if ((b[20] & 0xFF) != 0x2F) {
                    yield null;
                }
                int bits = (b[21] & 0xFF) | (b[22] & 0xFF) << 8 | (b[23] & 0xFF) << 16 | (b[24] & 0xFF) << 24;
                yield new int[] {(bits & 0x3FFF) + 1, ((bits >>> 14) & 0x3FFF) + 1};
            }
            case "VP8X" -> new int[] {le24(b, 24) + 1, le24(b, 27) + 1};
            default -> null;
        };
    }

    private static int le16(byte[] b, int offset) {
        return (b[offset] & 0xFF) | (b[offset + 1] & 0xFF) << 8;
    }

    private static int le24(byte[] b, int offset) {
        return (b[offset] & 0xFF) | (b[offset + 1] & 0xFF) << 8 | (b[offset + 2] & 0xFF) << 16;
    }

    private static ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
