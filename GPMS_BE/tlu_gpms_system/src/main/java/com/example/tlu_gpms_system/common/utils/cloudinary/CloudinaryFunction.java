package com.example.tlu_gpms_system.common.utils.cloudinary;

import org.springframework.web.multipart.MultipartFile;

public interface CloudinaryFunction {
   String uploadImage(MultipartFile multipartFile);
   String uploadFile(MultipartFile multipartFile);
   boolean deleteImage(String publicId);

   // Upload tài liệu (pdf, docx, xlsx, zip...) dạng resource_type "raw" vào thư mục folder
   CloudinaryUploadResult uploadFile(MultipartFile multipartFile, String folder);

   // Upload tài liệu do server tự sinh (vd phiếu chấm .docx) dạng "raw" vào thư mục folder
   CloudinaryUploadResult uploadFile(byte[] content, String fileName, String folder);

   // Xóa tài liệu đã upload bằng uploadFile (resource_type "raw")
   boolean deleteFile(String publicId);
}
