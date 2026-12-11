package EdDYON.guaniao.client.camera;

import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

/** Known diagnostics only. Arbitrary exception text, paths and server responses stay out of the GUI. */
public final class CameraErrorMessages {
    private static final String PREFIX = "error.guaniao.camera.";
    private static final Pattern HTTP_STATUS = Pattern.compile("相册请求失败（([1-5][0-9]{2})）");
    private static final Map<String, String> DIAGNOSTICS = Map.ofEntries(
            Map.entry("相册返回了无效的列表", "invalid_list"),
            Map.entry("相册数量无效", "invalid_count"),
            Map.entry("相册返回了无效的照片信息", "invalid_photo_info"),
            Map.entry("相册列表格式错误", "list_format"),
            Map.entry("这件作品暂时无法点赞", "cannot_like"),
            Map.entry("点赞结果与作品不一致，请刷新重试", "like_mismatch"),
            Map.entry("点赞结果未确认，请刷新后重试", "like_unconfirmed"),
            Map.entry("点赞结果格式错误，请刷新后重试", "like_format"),
            Map.entry("原图解码信息不一致", "image_info_mismatch"),
            Map.entry("图片无法解码", "decode_failed"),
            Map.entry("相册返回了无效的相框列表", "invalid_frame_list"),
            Map.entry("相册返回了无效的相框信息", "invalid_frame_info"),
            Map.entry("相框列表格式错误", "frame_list_format"),
            Map.entry("相框校验失败，未导入或保存", "frame_checksum"),
            Map.entry("相框内容与预览不一致", "frame_preview_mismatch"),
            Map.entry("上传结果未确认，请检查审核结果", "upload_unconfirmed"),
            Map.entry("此相框未通过审核，重复上传不会重新提交", "frame_rejected"),
            Map.entry("上传结果格式错误", "upload_format"),
            Map.entry("同名本地文件不同，未覆盖", "file_conflict"),
            Map.entry("照片校验失败，请重新打开照片", "photo_checksum"),
            Map.entry("这张照片未通过审核，重复上传不会重新提交", "photo_rejected"),
            Map.entry("无法举报这件作品", "cannot_report"),
            Map.entry("请填写有效举报原因，最多一千字", "report_reason"),
            Map.entry("举报结果未确认，请稍后重试", "report_unconfirmed"),
            Map.entry("举报结果格式错误，请稍后重试", "report_format"),
            Map.entry("图片内容无效", "invalid_image"),
            Map.entry("照片信息已变化，请刷新重试", "photo_changed"),
            Map.entry("相册照片信息无效", "invalid_photo_metadata"),
            Map.entry("图片校验失败，未显示或保存", "image_checksum"),
            Map.entry("缩略图尺寸过大", "thumbnail_size"),
            Map.entry("原图信息不一致", "original_mismatch"),
            Map.entry("相册请求已取消", "cancelled"),
            Map.entry("服务器响应过大", "response_size"),
            Map.entry("相册暂时拒绝此请求，请稍后重试", "refused"),
            Map.entry("相框分享暂不可用，请稍后重试", "frame_unavailable"),
            Map.entry("照片不可用，可能尚未审核或已移除", "photo_unavailable"),
            Map.entry("作品超过服务器大小限制", "server_size"),
            Map.entry("投稿额度已用完，请等待额度恢复", "quota"),
            Map.entry("投稿过于频繁，请稍后重试", "submit_rate"),
            Map.entry("浏览过于频繁，请稍后重试", "browse_rate"),
            Map.entry("相册容量已满，投稿暂停；仍可浏览", "capacity"),
            Map.entry("相册正在只读维护，投稿暂停；仍可浏览", "read_only"),
            Map.entry("相册备份待更新，投稿暂停；仍可浏览", "backup_stale"),
            Map.entry("相册服务繁忙或维护中，请稍后重试", "busy"),
            Map.entry("官方相册返回了异常跳转，请稍后重试", "redirect"),
            Map.entry("举报内容无效，请检查原因后重试", "report_invalid"),
            Map.entry("这件作品已不可举报，可能已被移除", "report_removed"),
            Map.entry("举报处理队列已满，请稍后重试", "report_full"),
            Map.entry("举报过于频繁，请稍后重试", "report_rate"),
            Map.entry("相册正在维护，暂时无法接收举报", "report_maintenance"),
            Map.entry("点赞信息无效，请检查本地配置", "like_invalid"),
            Map.entry("这件作品已不可点赞，可能已被撤下", "like_removed"),
            Map.entry("点赞记录已满，请稍后重试", "like_full"),
            Map.entry("点赞过于频繁，请稍后重试", "like_rate"),
            Map.entry("相册正在维护，暂时无法修改点赞", "like_maintenance"),
            Map.entry("照片大小无效", "photo_size"),
            Map.entry("相册只支持 JPEG 和 PNG", "image_format"),
            Map.entry("照片尺寸超出限制", "photo_dimensions"),
            Map.entry("照片介绍超出长度限制，或含有控制字符", "description"),
            Map.entry("照片标题或作者超出长度限制，或含有控制字符", "photo_title_author"),
            Map.entry("HTTPS 证书验证失败，请检查证书、地址及有效期", "certificate"),
            Map.entry("连接超时，请稍后重试", "timeout"),
            Map.entry("无法连接相册服务器", "unreachable"),
            Map.entry("相册连接提前断开，请稍后重试", "disconnected"),
            Map.entry("HTTPS 连接未能建立，请检查网络或稍后重试", "tls"),
            Map.entry("相册操作失败，请稍后重试", "failed"),
            Map.entry("相框方案版本不受支持", "frame_version"),
            Map.entry("相框尺寸必须大于零", "frame_dimensions"),
            Map.entry("相框轮廓必须为三十二行", "frame_mask"),
            Map.entry("相框装饰过多", "frame_pieces"),
            Map.entry("相框锁定标记无效", "frame_lock"),
            Map.entry("相框方案字段或范围无效", "frame_fields"),
            Map.entry("相框方案文件过大", "frame_file_large"),
            Map.entry("相框方案文件不存在或过大", "frame_file_missing"),
            Map.entry("相框方案格式不受支持", "frame_format_unsupported"),
            Map.entry("相框方案格式无效", "frame_format"),
            Map.entry("未找到本地相框方案", "frame_not_found"),
            Map.entry("只能删除本地方案目录中的文件", "frame_delete_path"),
            Map.entry("本地相框方案文件无效", "frame_file_invalid"),
            Map.entry("本地相框方案已更改，请刷新后重试", "frame_changed"),
            Map.entry("相框方案文件大小无效", "frame_file_size"),
            Map.entry("相框方案结构过于复杂", "frame_complex"),
            Map.entry("相框方案含重复或无效字段", "frame_duplicate"),
            Map.entry("相框方案文字过长", "frame_text"),
            Map.entry("相框方案数值无效", "frame_number"),
            Map.entry("相框方案包含不支持的数据", "frame_data"),
            Map.entry("相框方案字段不完整或包含未知内容", "frame_unknown_fields"),
            Map.entry("共享相框暂只支持原版材质", "frame_vanilla"),
            Map.entry("相框包含暂不支持分享的材质或装饰", "frame_materials"),
            Map.entry("标题或介绍过长，或包含不支持的字符", "frame_metadata"),
            Map.entry("点赞记录配置不可用，请检查本地配置", "like_config"),
            Map.entry("点赞记录配置无效", "like_config_invalid"),
            Map.entry("Frame design library is too large", "library_large"),
            Map.entry("Unsupported frame design library version", "library_version"),
            Map.entry("A design name is required", "library_name"),
            Map.entry("The local design library is full", "library_full"),
            Map.entry("Local frame design is no longer available", "library_missing"),
            Map.entry("Invalid local frame design library", "library_invalid"),
            Map.entry("Local frame design changed; refresh before deleting", "library_design_changed"),
            Map.entry("Local frame design library changed; refresh before deleting", "library_changed"),
            Map.entry("Invalid photograph dimensions", "invalid_dimensions"),
            Map.entry("Photograph remains too large after JPEG compression", "jpeg_size"),
            Map.entry("Invalid compressed photograph size", "compressed_size"),
            Map.entry("Unable to read photograph data", "read_photo"),
            Map.entry("Unsupported photograph format", "unsupported_photo"),
            Map.entry("Photograph must be JPEG", "jpeg_required"),
            Map.entry("JPEG writer is unavailable", "jpeg_writer"),
            Map.entry("Photograph does not exist", "photo_missing"),
            Map.entry("Photograph file has an invalid size", "photo_file_size"),
            Map.entry("Photograph file is not JPEG", "photo_not_jpeg"),
            Map.entry("Photograph is not in the trash", "photo_not_trashed"),
            Map.entry("Photograph has no pixel data.", "photo_no_pixels"),
            Map.entry("Photograph is still downloading.", "photo_downloading")
    );

    private CameraErrorMessages() { }

    public static String text(String key, Object... args) {
        return Component.translatable(PREFIX + key, args).getString();
    }

    /** Null means the caller must show a generic localized failure. */
    public static String known(String diagnostic) {
        if (diagnostic == null) return null;
        String key = DIAGNOSTICS.get(diagnostic);
        if (key != null) return text(key);
        var status = HTTP_STATUS.matcher(diagnostic);
        return status.matches() ? text("http_status", status.group(1)) : null;
    }
}
