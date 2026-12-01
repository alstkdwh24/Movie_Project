package com.example.movie.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UploadFilesTest {

    @Test
    void 저장_이름은_UUID와_소문자_허용_확장자다() {
        assertThat(UploadFiles.storedName("포스터 최종.PNG"))
                .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.png");
        assertThat(UploadFiles.storedName("../../evil.jpg")).endsWith(".jpg").doesNotContain("/").doesNotContain("..");
        assertThat(UploadFiles.storedName("a.webp")).isNotEqualTo(UploadFiles.storedName("a.webp"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"shell.jsp", "page.html", "a.svg", "noext", "dot.", "image.jpg.exe"})
    void 허용하지_않는_확장자는_400(String name) {
        assertThatThrownBy(() -> UploadFiles.storedName(name))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("400");
    }

    @Test
    void 업로드_루트_안의_경로만_돌려준다() {
        Path root = Paths.get("build/test-upload").toAbsolutePath().normalize();

        assertThat(UploadFiles.resolveInside("build/test-upload", "20261201", "a.png"))
                .isEqualTo(root.resolve("20261201").resolve("a.png"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../../a.png", "../../etc/passwd", "x/../../../a.png"})
    void 루트_밖을_가리키는_파일명은_400(String name) {
        assertThatThrownBy(() -> UploadFiles.resolveInside("build/test-upload", "20261201", name))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void 루트_밖을_가리키는_폴더도_400() {
        assertThatThrownBy(() -> UploadFiles.resolveInside("build/test-upload", "../outside", "a.png"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", ".", "..", "...", "../x", "..\\x", "a/b", "a\\b", "a/b.png", "a\\b.png", "C:a.png", "20261201/..", "a\0.png"})
    void 이미지_주소_조각에_상위_경로나_구분자가_있으면_400(String segment) {
        assertThatThrownBy(() -> UploadFiles.requireSafeSegment(segment))
                .isInstanceOf(ResponseStatusException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"20261201", "3f2a.png", "예전 포스터.jpg", "a..b.jpg", "poster..jpg", "..a.png"})
    void 정상_조각은_그대로(String segment) {
        assertThat(UploadFiles.requireSafeSegment(segment)).isEqualTo(segment);
    }

    @Test
    void 업로드_폴더에_있는_이미지를_먼저_준다(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("20261201"));
        Files.write(root.resolve("20261201").resolve("new.png"), new byte[]{1, 2, 3});

        ResponseEntity<Resource> response = UploadFiles.imageResponse(root.toString(), "20261201", "new.png");

        assertThat(response.getBody()).isInstanceOf(FileSystemResource.class);
        assertThat(response.getBody().contentLength()).isEqualTo(3);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_PNG);
    }

    @Test
    void 업로드_폴더에_없으면_jar에_든_샘플_이미지를_준다(@TempDir Path root) {
        ResponseEntity<Resource> response = UploadFiles.imageResponse(root.toString(), "20241126", "Java_Logo.png");

        assertThat(response.getBody()).isInstanceOf(ClassPathResource.class);
        assertThat(response.getBody().exists()).isTrue();
    }

    @Test
    void 이미지_확장자가_아닌_파일은_있어도_404(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("20261201"));
        Files.write(root.resolve("20261201").resolve("x.html"), new byte[]{1});

        assertThatThrownBy(() -> UploadFiles.imageResponse(root.toString(), "20261201", "x.html"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }

    @Test
    void 어디에도_없는_이미지는_404(@TempDir Path root) {
        assertThatThrownBy(() -> UploadFiles.imageResponse(root.toString(), "20261201", "none.png"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");
    }
}
