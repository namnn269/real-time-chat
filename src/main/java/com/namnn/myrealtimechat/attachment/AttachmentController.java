package com.namnn.myrealtimechat.attachment;

import com.namnn.myrealtimechat.auth.CurrentUser;
import com.namnn.myrealtimechat.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/attachments")
@RequiredArgsConstructor
public class AttachmentController {
    private final AttachmentService attachmentService;
    private final CurrentUser currentUser;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<AttachmentView> upload(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(attachmentService.upload(currentUser.id(), file));
    }
}
