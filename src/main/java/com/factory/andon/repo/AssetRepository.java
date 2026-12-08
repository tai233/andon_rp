package com.factory.andon.repo;

import com.factory.andon.model.AndonAsset;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AssetRepository extends JpaRepository<AndonAsset, String> {
    @Query("select a from AndonAsset a join fetch a.device order by a.assetCode")
    List<AndonAsset> findAllWithDevice();

    List<AndonAsset> findByDeviceQrNameOrderByAssetCodeAsc(String qrName);

    List<AndonAsset> findByDeviceQrNameAndActiveTrueOrderByAssetCodeAsc(String qrName);
}
