package com.example.movie.RestController;

import com.example.movie.util.UploadFiles;
import com.example.movie.ImageProperties.ImageProperties;
import com.example.movie.commandVO.MainsVO.EventVO_Board;
import com.example.movie.commandVO.MainsVO.MovieVO;
import com.example.movie.movie_image_service.Movie_Image_Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpSession;
import java.io.File;
import java.io.IOException;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@RestController
public class Movie_Resist_RestController {

    @Value("${project.upload.path}")
    private String uploadPath;

    @Autowired
    private ResourceLoader resourceLoader;

    @Autowired
    @Qualifier("movie_Image_Service")
    private Movie_Image_Service movie_Image_Service;

    String filePath = "";
    private Process logger;

    public String makeFolder() {
        filePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        File file = new File(uploadPath + '/' + filePath);
        if (!file.exists()) { //해당 파일이 있으면 true, 없으면!
            file.mkdirs();
        }
        return filePath;
    }


    @PostMapping(value = "/api/movies", consumes = "Multipart/form-data")
    public ResponseEntity<MovieVO> movie_resist_two(@RequestParam("movie_title") String movie_title,
                                                    @RequestParam("file") MultipartFile movie_resist_file
            , @RequestParam("movie_textarea") String movie_textarea,
                                                    @RequestParam("movie_filename") String movie_filename,
                                                    @RequestParam("uploadPaths") String uploadPaths) throws IOException {

        long size = movie_resist_file.getSize();
//        String uuid=UUID.randomUUID().toString();
        String filePath = makeFolder();
        uploadPaths = uploadPath;
        String storedName = UploadFiles.storedName(movie_resist_file.getOriginalFilename()); // 클라이언트 파일명은 확장자 확인에만 쓴다
        String savePath = uploadPath + "/" + filePath + "/" + storedName;
//        String name=uuid+movie_filename;
//        System.out.println("savePath_two:"+savePath_two);
        System.out.println("파일명:" + movie_filename); //원본파일명 DB저장
        System.out.println("파일 사이즈:" + size); //폴더명 DB저장
//        System.out.println("파일 구분:" + uuid); //파일 구분 DB저장
        System.out.println("업로그 할 경로:" + savePath); //업로드할 경로 저장


        File saveFile = UploadFiles.resolveInside(uploadPath, filePath, storedName).toFile();

        movie_resist_file.transferTo(saveFile);//업로드 바로
        System.out.println();
        MovieVO vo = new MovieVO();
        vo.setFilePath(filePath);
        vo.setUploadPaths(uploadPaths);
        vo.setMovie_title(movie_title);
        vo.setMovie_filename(storedName); // 이미지 주소(/images/movies/{날짜}/{파일명})에 쓰이는 이름
//        vo.setUuid(uuid);
        vo.setSize(size);
        vo.setMovie_resist_filePath(savePath);
        vo.setMovie_textarea(movie_textarea);
        int Movie_resist_people = movie_Image_Service.movie_resist(vo);

        return ResponseEntity.ok(MovieVO.builder().build());
    }



    @GetMapping("/images/movies/{filePaths}/{movie_filename_two}")
    @ResponseBody
    public ResponseEntity<Resource> serveFile(@PathVariable String filePaths, @PathVariable String movie_filename_two) {
        UploadFiles.requireSafeSegment(filePaths);
        UploadFiles.requireSafeSegment(movie_filename_two);
        try {
//            Path path = Path.of("C:/Users/alstk/2course/JAVA/portfolio_project/movie_resist/files/" + filePaths + "/" + movie_filename_two);
            Resource resource= resourceLoader.getResource("classpath:/static/css/uploadImage/files/" + filePaths + "/"+ movie_filename_two);
            String fileName=resource.getFilename();
            String mimeType = URLConnection.guessContentTypeFromName(fileName);

//                   String fileName = resource.getFilename();
            return ResponseEntity.ok()
                    .contentType(MediaType.valueOf(mimeType)) // 이미지 형식에 맞게 설정
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + resource.getFilename() + "\"")
                    .body(resource);
        } catch (Exception e) {

            return ResponseEntity.internalServerError().build(); // 500 Internal Server Error 반환
        }

    }

//    @GetMapping("/files/{filePaths}/{movie_filename_two}/{movietitles}")
//    @ResponseBody
//    public ResponseEntity<Resource> serveFile(@PathVariable String filePaths, @PathVariable String movie_filename_two, @PathVariable String movietitles) {
//        System.out.println("finalFilename_one"+ filePath);
//        try {
//            Path path = Path.of("C:/Users/alstk/2course/JAVA/portfolio_project/movie_resist/files/" + filePaths + "/" + movie_filename_two);
//            File file = path.toFile();
//            String mimeType = Files.probeContentType(path);
//            MediaType mediaType = MediaType.parseMediaType(mimeType != null ? mimeType : "application/octet-stream");
//
//            return ResponseEntity.ok()
//                    .contentType(mediaType) // 이미지 형식에 맞게 설정
//                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getName() + "\"")
//                    .body(new org.springframework.core.io.FileSystemResource(file));
//        } catch (Exception e) {
//
//            return ResponseEntity.internalServerError().build(); // 500 Internal Server Error 반환
//        }
//
//    }
}

