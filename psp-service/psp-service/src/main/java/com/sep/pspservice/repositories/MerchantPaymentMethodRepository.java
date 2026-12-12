package com.sep.pspservice.repositories;

import com.sep.pspservice.entities.MerchantPaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MerchantPaymentMethodRepository extends JpaRepository<MerchantPaymentMethod, UUID> {

    @Query("""
            SELECT mpm FROM MerchantPaymentMethod mpm
            JOIN FETCH mpm.paymentMethod
            WHERE mpm.merchant.id = :merchantId
              AND mpm.active = true
            """)
    List<MerchantPaymentMethod> findActiveByMerchantId(@Param("merchantId") UUID merchantId);

    @Query("""
            SELECT mpm FROM MerchantPaymentMethod mpm
            JOIN FETCH mpm.paymentMethod pm
            WHERE mpm.merchant.id = :merchantId
              AND pm.code = :code
              AND mpm.active = true
            """)
    Optional<MerchantPaymentMethod> findActiveByMerchantIdAndCode(@Param("merchantId") UUID merchantId,
                                                                  @Param("code") String code);
}