package com.ggbond.defectdetection.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 检测图片 SHA-256 哈希存证记录，用于上链前查重与后续溯源。
 * 对应数据库表：detect_image_hash
 */
@Data
@TableName("detect_image_hash")
public class DetectImageHash {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String imageHash;      // 图片 SHA-256（64 位小写十六进制，唯一）

    private String imageName;      // 图片文件名

    private String recordKey;      // 关联 detectChain 记录 key

    private String workpieceNo;    // 半轴编号

    private String defectCategory; // 缺陷类别

    private String source;         // detected / pending / hashWorkbench

    private Integer onChain;       // 是否已上链：0-未上链，1-已上链

    private String txHash;         // 链上交易哈希

    private Long blockNumber;      // 区块高度

    private String chainFileHash;  // 上链写入的 bytes32 哈希

    private String storeTime;      // 上链时间

    private LocalDateTime createdAt;
}
