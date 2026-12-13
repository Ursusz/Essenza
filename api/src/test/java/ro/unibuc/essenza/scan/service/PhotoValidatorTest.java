package ro.unibuc.essenza.scan.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ro.unibuc.essenza.common.exception.ApiException;
import ro.unibuc.essenza.scan.domain.ImageFormat;
import ro.unibuc.essenza.support.TestPhotos;

class PhotoValidatorTest {

    private final PhotoValidator validator = new PhotoValidator();

    @Test
    void acceptsJpegAndReadsItsSize() {
        PhotoValidator.ValidPhoto photo = validator.validate(TestPhotos.jpeg(640, 480));

        assertThat(photo.format()).isEqualTo(ImageFormat.JPEG);
        assertThat(photo.width()).isEqualTo(640);
        assertThat(photo.height()).isEqualTo(480);
    }

    @Test
    void acceptsPng() {
        assertThat(validator.validate(TestPhotos.png(300, 200)).format()).isEqualTo(ImageFormat.PNG);
    }

    @Test
    void acceptsWebpFromHeader() {
        PhotoValidator.ValidPhoto photo = validator.validate(TestPhotos.webpHeader(1280, 960));

        assertThat(photo.format()).isEqualTo(ImageFormat.WEBP);
        assertThat(photo.width()).isEqualTo(1280);
        assertThat(photo.height()).isEqualTo(960);
    }

    @Test
    void detectsTypeFromContentNotName() {
        byte[] pdf = "%PDF-1.7 not an image".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> validator.validate(pdf))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
                    assertThat(e.getCode()).isEqualTo("UNSUPPORTED_PHOTO");
                });
    }

    @Test
    void rejectsEmptyFile() {
        assertThatThrownBy(() -> validator.validate(new byte[0]))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void rejectsFilesOver8Mb() {
        byte[] big = new byte[(int) PhotoValidator.MAX_BYTES + 1];

        assertThatThrownBy(() -> validator.validate(big))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE));
    }

    @Test
    void rejectsTruncatedJpeg() {
        byte[] truncated = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};

        assertThatThrownBy(() -> validator.validate(truncated))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo("UNREADABLE_PHOTO"));
    }

    @Test
    void rejectsHugeDimensions() {
        assertThatThrownBy(() -> validator.validate(TestPhotos.webpHeader(20_000, 100)))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo("PHOTO_DIMENSIONS"));
    }
}
