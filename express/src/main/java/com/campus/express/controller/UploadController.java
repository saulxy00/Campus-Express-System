package com.campus.express.controller;

import com.campus.express.common.Result;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

/**
 * 文件上传：前端选图 → 存到本机磁盘 → 返回 /files/xxx → 前端再把这个路径提交给其它接口。
 * 二进制不进数据库：存库会让表变大、查询变慢、备份变重，通用做法是文件落盘、库里只存路径。
 */
@RestController
@RequestMapping("/api")
public class UploadController {

    // 上传根目录：放在“启动目录/uploads”下，换电脑也不用改代码；必须和 WebConfig 里的静态映射保持一致
    private static final Path UPLOAD_DIR = Paths.get(System.getProperty("user.dir"), "uploads");

    // 白名单：只允许图片扩展名，防止有人传 .exe/.jsp 这类可执行文件上来
    private static final List<String> ALLOWED_EXT = List.of(".jpg", ".jpeg", ".png");

    /** POST /api/upload：表单字段名必须是 file；接口在 /api/** 内，调用时必须带 Authorization 头 */
    @PostMapping("/upload")
    public Result<String> upload(@RequestParam("file") MultipartFile file) throws IOException {   // 【接收·表单文件】multipart 字段名 file
        if (file == null || file.isEmpty()) {
            return Result.fail("文件不能为空");
        }
        // 1. 取扩展名：原始文件名可能带中文、甚至带 ../ 路径，只信最后一个点之后的部分
        String original = file.getOriginalFilename();
        String ext = "";
        if (original != null && original.lastIndexOf('.') >= 0) {
            ext = original.substring(original.lastIndexOf('.')).toLowerCase();
        }
        if (!ALLOWED_EXT.contains(ext)) {
            return Result.fail("只支持 jpg / jpeg / png 图片");
        }
        // 2. 目录不存在就创建（第一次上传时还没有这个目录）
        Path dir = UPLOAD_DIR;
        Files.createDirectories(dir);
        // 3. 用 UUID 重命名：避免同名覆盖，也避免原始文件名里的中文和特殊字符出问题
        String fileName = UUID.randomUUID().toString().replace("-", "") + ext;
        file.transferTo(dir.resolve(fileName).toFile());
        // 4. 只返回相对路径，不暴露服务器磁盘结构
        return Result.ok("/files/" + fileName);
    }
}
