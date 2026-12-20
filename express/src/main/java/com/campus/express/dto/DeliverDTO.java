package com.campus.express.dto;

/** 送达入参：deliverImage 必传（“确实送到了”的唯一证据），courierNote 可选，例如“已放门口”。 */
public record DeliverDTO(String deliverImage, String courierNote) {
}
