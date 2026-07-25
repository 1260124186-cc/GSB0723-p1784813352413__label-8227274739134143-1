package com.hazard.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class FollowUpVO {
    private Long id;
    private Long mainHazardId;
    private Long reporterId;
    private String reporterName;
    private LocalDateTime reportTime;
    private String reportTimeText;
    private String supplementaryDesc;
    private List<String> imageUrls;
}
