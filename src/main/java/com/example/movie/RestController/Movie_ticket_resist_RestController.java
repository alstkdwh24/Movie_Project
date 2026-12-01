package com.example.movie.RestController;

import org.springframework.web.util.HtmlUtils;

import com.example.movie.util.UploadFiles;
import com.example.movie.commandVO.MainsVO.Movie_gifticonVO;
import com.example.movie.commandVO.MainsVO.Movie_ticketVO;
import com.example.movie.commandVO.Response.Movie_gifticonVO_Responses;
import com.example.movie.commandVO.Response.Movie_ticketVO_Responses;
import com.example.movie.movie_image_service.Movie_Image_Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

@RestController
public class Movie_ticket_resist_RestController {
    @Value("${project.upload.path}")
    private String uploadPath;


    @Autowired
    private ResourceLoader resourceLoader;

    public String UploadPaths;

    public String imageUrl;

    public String filePath;
    public String filenames;
    @Autowired
    @Qualifier("movie_Image_Service")
    private Movie_Image_Service movie_Image_Service;

    public String makeFolder() {
        filePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        File file = new File(uploadPath + "/" + filePath);
        if (!file.exists()) {
            file.mkdirs();
        }
        return filePath;
    }


    @PostMapping(value = "/api/movie-tickets",  consumes = "Multipart/form-data")
    public ResponseEntity<Movie_ticketVO> movie_ticket_resist(@RequestParam("movie_ticket_name") String movie_ticket_name,
                                                              @RequestParam("movie_ticket_filename") String movie_ticket_filename,
                                                              @RequestParam("movie_ticket_file")MultipartFile movie_ticket_file,
                                                              @RequestParam("resist_textarea") String resist_textarea,
                                                              @RequestParam("uploadPaths") String uploadPaths) throws IOException {

        long size=movie_ticket_file.getSize();
        String filePath=makeFolder();
        uploadPaths = uploadPath;
        String storedName = UploadFiles.storedName(movie_ticket_file.getOriginalFilename()); // 클라이언트 파일명은 확장자 확인에만 쓴다
        String savePath=uploadPath+ "/" +filePath+ "/" + storedName;

        File saveFile = UploadFiles.resolveInside(uploadPath, filePath, storedName).toFile();
        movie_ticket_file.transferTo(saveFile);
        Movie_ticketVO vo =new Movie_ticketVO();
        vo.setResist_textarea(resist_textarea);
        vo.setSize(size);
        vo.setUploadPaths(uploadPaths);
        vo.setMovie_filepath(savePath);
        vo.setMovie_ticket_filename(storedName);
        vo.setMovie_ticket_name(movie_ticket_name);
        vo.setFilePath(filePath);
        int movie_ticket_resist=movie_Image_Service.movie_ticket_resist(vo);

        if (movie_ticket_resist == 1) {
            return ResponseEntity.ok(Movie_ticketVO.builder().build());
        }else{
            return null;
        }
    }

    @GetMapping("/api/movie-tickets")
    public ResponseEntity<ArrayList<Movie_ticketVO_Responses>> movie_ticket_resist_list(Movie_ticketVO vo, Model model){
        ArrayList<Movie_ticketVO> Movie_ticket_list=movie_Image_Service.movie_ticket_resist_list(vo);
        ArrayList<Movie_ticketVO_Responses> movie_ticketVO_Responses_two=new ArrayList<>();

        for(Movie_ticketVO movie_ticket_list: Movie_ticket_list){
            Movie_ticketVO_Responses movie_ticketVO_responses=new Movie_ticketVO_Responses();
            movie_ticketVO_responses.setMovie_ticket_url(movie_ticket_list.getUploadPaths());
            movie_ticketVO_responses.setMovie_ticket_filename(movie_ticket_list.getMovie_ticket_filename());
            movie_ticketVO_responses.setMovie_filepath(movie_ticket_list.getMovie_filepath());
            movie_ticketVO_responses.setMovie_ticket_name(movie_ticket_list.getMovie_ticket_name());
            movie_ticketVO_responses.setFilePath(movie_ticket_list.getFilePath());
            String movie_ticket_htmlContent=create_ticket(movie_ticket_list);
            movie_ticketVO_responses.setMovie_ticket_htmlContent(movie_ticket_htmlContent);
            movie_ticketVO_Responses_two.add(movie_ticketVO_responses);

            model.addAttribute("movie_ticket_htmlContent",movie_ticket_htmlContent);


        }


        return ResponseEntity.ok(movie_ticketVO_Responses_two);
    }

    private String create_ticket(Movie_ticketVO movie_ticket_list){

        String movie_ticket_htmlContent = "<div class=\"ant_three\">" +
                "<div class=\"contents_img\" id=\"contents_img_two\">" +
                "</div>" +
                "<div class=\"contents_ant\">" +
                "<div class=\"ant_big_title\">" +
                HtmlUtils.htmlEscape(String.valueOf(movie_ticket_list.getMovie_ticket_name())) +
                "</div>" +
                "<div class=\"ant_big_title\">" +
                HtmlUtils.htmlEscape(String.valueOf(movie_ticket_list.getResist_textarea())) +
                "</div>" +
                "</div>" +
                "</div>";

    return movie_ticket_htmlContent;
    }

    @GetMapping("/images/movie-tickets/{filePath}/{movie_ticket_filename}")
    public ResponseEntity<Resource> movie_ticket_image(@PathVariable String filePath, @PathVariable String movie_ticket_filename) throws IOException {
        UploadFiles.requireSafeSegment(filePath);
        UploadFiles.requireSafeSegment(movie_ticket_filename);

        Resource resource= resourceLoader.getResource("classpath:/static/css/uploadImage/files/" + filePath + "/"+ movie_ticket_filename);
        String fileName = resource.getFilename();
        String mimeType = URLConnection.guessContentTypeFromName(fileName);
        MediaType mediaType=MediaType.parseMediaType(mimeType !=null? mimeType:"application/octet-stream\"");


        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,"inline; filename=\"" + resource.getFilename() + "\"")
                .body(resource);

    }

    // 상점 화면용 목록(응답 HTML 조각이 메인용과 다르다)
    @GetMapping(value = "/api/movie-tickets", params = "layout=store")
    public ResponseEntity<ArrayList<Movie_ticketVO_Responses>> movie_ticket_resist_list_two(Movie_ticketVO vo, Model model){
        ArrayList<Movie_ticketVO> movie_ticketVOS=movie_Image_Service.movie_ticketVOS_list(vo);
        ArrayList<Movie_ticketVO_Responses> movie_ticketVO_responses=new ArrayList<>();
        for(Movie_ticketVO movie_ticketVO_two: movie_ticketVOS){
            Movie_ticketVO_Responses movie_ticketVO_responses1=new Movie_ticketVO_Responses();
            movie_ticketVO_responses1.setFilePath(movie_ticketVO_two.getFilePath());
            movie_ticketVO_responses1.setMovie_ticket_filename(movie_ticketVO_two.getMovie_ticket_filename());
            movie_ticketVO_responses1.setMovie_ticket_name(movie_ticketVO_two.getMovie_ticket_name());
            movie_ticketVO_responses1.setMovie_filepath(movie_ticketVO_two.getMovie_filepath());
            movie_ticketVO_responses1.setFilePath(movie_ticketVO_two.getFilePath());

            String movie_ticket_htmlContent=movie_ticket_htmlContent_createElement(movie_ticketVO_two);
            movie_ticketVO_responses1.setMovie_ticket_htmlContent(movie_ticket_htmlContent);
            movie_ticketVO_responses.add(movie_ticketVO_responses1);

            model.addAttribute("movie_ticket_htmlContent",movie_ticket_htmlContent);
        }
        return ResponseEntity.ok(movie_ticketVO_responses);
    }

    private String movie_ticket_htmlContent_createElement(Movie_ticketVO movie_ticketVO_two){
        String movie_ticket_htmlContent = "<div class=\"body_gift\">" +
                "<div class=\"gift_img_two\">" +
                "</div>" +
                "<div class=\"gift_title\">" +
                "<div class=\"gift_title_big\">" +
                HtmlUtils.htmlEscape(String.valueOf(movie_ticketVO_two.getMovie_ticket_name())) +
                "</div>" +
                "<div class=\"gift_title_small\">" +
                HtmlUtils.htmlEscape(String.valueOf(movie_ticketVO_two.getResist_textarea())) +
                "</div>" +
                "</div>" +
                "</div>";
        return movie_ticket_htmlContent;
    }





    //코드보관
//    @GetMapping("/popcon_store/movie_ticket_resist_list_two/files/{filePath_ticket}/{movie_ticket_filename_array}")
//    public ResponseEntity<Resource> movie_ticket_filename_array(@PathVariable String filePath_ticket, @PathVariable String movie_ticket_filename_array) throws IOException {
//
//        Path path= Path.of("C:/Users/alstk/2course/JAVA/portfolio_project/movie_resist/files/"+ filePath_ticket + "/"+ movie_ticket_filename_array);
//        File file=path.toFile();
//        String mimeType= Files.probeContentType(path);
//        MediaType mediaType=MediaType.parseMediaType(mimeType !=null? mimeType:"application/octet-stream\"");
//
//
//        return ResponseEntity.ok()
//                .contentType(mediaType)
//                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; movie_ticket_filename=\"" + file.getName() + "\"")
//                .body(new org.springframework.core.io.FileSystemResource(file));
//    }
}
