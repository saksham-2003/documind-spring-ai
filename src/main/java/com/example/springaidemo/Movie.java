package com.example.springaidemo;

import lombok.Data;

@Data
public class Movie {
    private String movieName;
    private String leadActor;
    private String director;
    private int year;
}