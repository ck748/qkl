package com.ggbond.defectdetection.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工业相机自动抓拍上传与 AI 检测记录
 * 对应数据库表：camera_watch_record
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@TableName("camera_watch_record")
public class CameraWatchRecord {

    @TableId(type = IdType.AUTO)
    private Integer id;               // 自增主键

    private String fileName;          // 相机原始文件名

    private String storedName;        // 服务器存储唯一文件名

    private String filePath;          // 服务器物理存储路径

    private String webUrl;            // Web 访问路径

    private String fileSize;          // 格式化大小（如 124.50 KB）

    private Long fileBytes;           // 文件字节大小

    private LocalDateTime uploadTime; // 上传/捕获时间

    private String serverWatchDir;    // 归属的服务器端存储目录

    private String status;            // 处理状态：已上传/检测中/已检测/检测失败

    private String annotatedName;     // AI 带框结果图文件名

    private String aiStatus;          // AI 判定状态描述

    private Double confidence;        // AI 置信度

    private Integer isQualified;      // 是否合格：1-合格，0-不合格，null-未判定

    private Integer defectCount;      // 缺陷数量

    private String defectionsJson;    // 缺陷明细 JSON 数组

    private LocalDateTime detectTime; // AI 检测完成时间

    @TableLogic
    private Integer isDeleted;        // 逻辑删除：0-正常，1-已删除
}
