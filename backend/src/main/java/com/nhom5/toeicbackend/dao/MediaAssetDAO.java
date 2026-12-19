package com.nhom5.toeicbackend.dao;

import com.nhom5.toeicbackend.model.MediaAsset;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface MediaAssetDAO {
    MediaAsset save(MediaAsset asset);
    Optional<MediaAsset> findById(int id);
    Optional<MediaAsset> findByAssetCode(String assetCode);
    Optional<MediaAsset> findByFilePath(String filePath);
    List<Map<String, Object>> findAdminMediaAssets(String search, String mediaType, int limit, int offset);
    long countAdminMediaAssets(String search, String mediaType);
    long countReferences(int mediaId, String filePath);
    int updateAsset(MediaAsset asset);
    void replaceFilePathReferences(String oldPath, String newPath);
    long countOtherAssetsWithFilePath(int excludeId, String filePath);
    int deleteById(int id);
}
