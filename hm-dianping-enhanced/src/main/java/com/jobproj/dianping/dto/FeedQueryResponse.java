package com.jobproj.dianping.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class FeedQueryResponse {
    private List<BlogResponse> items;
    private long nextMinTime;
    private int nextOffset;
}