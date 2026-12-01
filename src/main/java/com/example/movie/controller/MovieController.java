package com.example.movie.controller;

import com.example.movie.ImageProperties.ImageProperties;
import com.example.movie.MovieService.MovieService;
import com.example.movie.commandVO.MainsVO.MovieVO;
import com.example.movie.movie_image_service.Movie_Image_Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.server.Session;
import org.springframework.core.io.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.HtmlUtils;
import retrofit2.http.Url;

import javax.servlet.http.HttpSession;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Controller


public class MovieController {

    @Autowired
    @Qualifier("movie_Image_Service")
    private Movie_Image_Service movie_image_service;


    private final ImageProperties imageProperties;

    @Autowired
    public MovieController(ImageProperties imageProperties) {
        this.imageProperties = imageProperties;
    }

    @Autowired
    @Qualifier("movieService")
    public MovieService movieService;
    public String imageUrl;

    public String filePath;
    public String filenames;

//    @GetMapping("/mains")
//    public String mains(HttpSession session, Model model, HttpSession session2, MovieVO vo) {
//        String roles = (String) session2.getAttribute("roles");
//        model.addAttribute("roles", roles);
//        // 세션에서 사용자 정보를 가져옵니다.
//        UserDetails userDetails = (UserDetails) session.getAttribute("user");
//        model.addAttribute("userSession", userDetails);
//        // 영화 목록을 가져옵니다.
//        ArrayList<MovieVO> movie_list = movie_image_service.movie_resist_list(vo);
//
//        System.out.println("movie_list: " + movie_list);
//
//        // 세션에 영화 목록 저장 (필요한 경우에만)
//        session.setAttribute("movie_list", movie_list);
//
//        // 모델에 영화 목록과 HTML 추가
//        model.addAttribute("movie_list", movie_list);
//
//        return "movie/mains"; // 뷰 이름 반환
//    }

    @GetMapping("/")
    @CrossOrigin(origins = "http://15.164.7.12:9494") // 적절한 출처 설정

    public ModelAndView movieVOResponseEntity(HttpSession session, Model model, HttpSession session2, MovieVO vo) {
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);
        // 세션에서 사용자 정보를 가져옵니다.
        UserDetails userDetails = (UserDetails) session.getAttribute("user");
        model.addAttribute("userSession", userDetails);
        // 영화 목록을 가져옵니다.
        ArrayList<MovieVO> movie_list = movie_image_service.movie_resist_list(vo);
        model.addAttribute("movie_list", movie_list);


        for (int i = 0; i < movie_list.toArray().length; i++) {

            String firstFile = movie_list.get(i).getFilePath() + "/" + movie_list.get(i).getMovie_filename();
            filenames = movie_list.get(i).getFilePath() + "/" + movie_list.get(i).getMovie_filename(); // 파일 이름만 사용

            System.out.println("filenames2:" + filenames);
            session.setAttribute("firstFile", firstFile);
            model.addAttribute("staticImageUrls", filenames);


        }

        // 세션에 영화 목록 저장 (필요한 경우)
        session.setAttribute("movie_list", movie_list);

        // ModelAndView 객체 생성
        ModelAndView modelAndView = new ModelAndView("movie/mains"); // "movieView"는 Thymeleaf 템플릿 이름입니다.

        // 영화 카드는 템플릿(mains.html)이 movie_list로 그린다. 서버에서 HTML 문자열을 만들지 않는다(제목이 HTML로 해석되지 않게)



        return modelAndView; // ModelAndView 반환
    }


}
