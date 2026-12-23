package com.stylesphere.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * Abstraction for file storage so local disk storage can later be swapped
 * for cloud storage (e.g. S3 or Cloudinary) without changing controllers or services.
 */
public interface StorageService {

    /**
     * Validates and stores an uploaded file inside the given folder,
     * returning the public URL path (for example "/uploads/products/&lt;uuid&gt;.jpg").
     */
    String store(MultipartFile file, String folder);

    /**
     * Deletes a previously stored local file if its URL starts with "/uploads/".
     * External URLs and missing files are safely ignored.
     */
    void deleteByUrl(String fileUrl);
}
