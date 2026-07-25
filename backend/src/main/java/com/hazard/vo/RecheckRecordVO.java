package com.hazard.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class RecheckRecordVO {
    private Long id;
    private Long hazardId;
    private Integer recheckResult;
    private String recheckResultText;
    private String recheckRemark;
    private Long recheckUserId;
    private String recheckUserName;
    private LocalDateTime recheckTime;
    private String recheckTimeText;
}
