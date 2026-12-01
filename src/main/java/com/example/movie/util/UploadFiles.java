package com.example.movie.util;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.net.URLConnection;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 관리자 이미지 등록·제공에서 클라이언트가 보낸 파일명·경로 조각을 그대로 경로에 쓰지 않기 위한 확인.
 * 잘못된 값은 400(ResponseStatusException)으로 끝낸다.
 */
public final class UploadFiles {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final String BUNDLED_IMAGE_DIR = "static/css/uploadImage/files/";

    private UploadFiles() {
    }

    /** 저장 이름은 서버가 정한다: UUID + 허용 확장자. 클라이언트 파일명은 확장자를 알아내는 데만 쓴다 */
    public static String storedName(String clientFilename) {
        String extension = extension(clientFilename);
        if (extension == null || !IMAGE_EXTENSIONS.contains(extension)) {
            throw badRequest("이미지 파일(jpg, jpeg, png, webp, gif)만 올릴 수 있습니다");
        }
        return UUID.randomUUID() + "." + extension;
    }

    /** root/folder/name 을 정규화해, 업로드 루트 밖을 가리키면 400 */
    public static Path resolveInside(String root, String folder, String name) {
        try {
            Path base = Paths.get(root).toAbsolutePath().normalize();
            Path target = base.resolve(folder).resolve(name).normalize();
            if (!target.startsWith(base) || target.equals(base)) {
                throw badRequest("업로드 경로가 올바르지 않습니다");
            }
            return target;
        } catch (InvalidPathException e) {
            throw badRequest("업로드 경로가 올바르지 않습니다");
        }
    }

    /**
     * 이미지 주소의 경로 조각(날짜 폴더·파일명). 비었거나 점으로만 된 조각('.', '..')이거나 경로 구분자가 있으면 400.
     * 'poster..jpg' 처럼 이름 가운데 '..' 이 든 예전 파일은 상위 경로가 아니므로 통과시킨다.
     * 제공 쪽은 조각을 이어 붙여 classpath 에서 읽으므로, 구분자 없는 한 조각이 '..' 만 아니면 폴더 밖으로 못 나간다.
     */
    public static String requireSafeSegment(String segment) {
        if (segment == null || segment.isBlank() || segment.chars().allMatch(c -> c == '.')
                || segment.indexOf('/') >= 0 || segment.indexOf('\\') >= 0
                || segment.indexOf(':') >= 0 || segment.indexOf('\0') >= 0) {
            throw badRequest("이미지 경로가 올바르지 않습니다");
        }
        return segment;
    }

    /**
     * 관리자 이미지 제공: 업로드 폴더(uploadRoot/날짜/파일)를 먼저 보고, 없으면 jar 에 든 예전 샘플 이미지를 본다.
     * 등록은 업로드 폴더에 저장하므로 classpath 만 보면 배포(jar)에서 새로 올린 이미지가 보이지 않는다. 둘 다 없으면 404.
     */
    public static ResponseEntity<Resource> imageResponse(String uploadRoot, String folder, String name) {
        requireSafeSegment(folder);
        requireSafeSegment(name);
        // 폴더에 이미지가 아닌 파일(.html 등)이 놓여도 같은 출처의 text/html 로 나가지 않게 이미지 확장자만 제공한다
        if (!IMAGE_EXTENSIONS.contains(String.valueOf(extension(name)))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없습니다");
        }

        Resource resource = new FileSystemResource(resolveInside(uploadRoot, folder, name));
        if (!resource.isReadable()) {
            resource = new ClassPathResource(BUNDLED_IMAGE_DIR + folder + "/" + name);
        }
        if (!resource.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "이미지를 찾을 수 없습니다");
        }

        String mimeType = URLConnection.guessContentTypeFromName(name);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType != null ? mimeType : "application/octet-stream"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(resource);
    }

    private static String extension(String filename) {
        if (filename == null) {
            return null;
        }
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return null;
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
