package com.danieloliveira.order_management.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DeviceTokenRequestDTO {

    @NotBlank
    private String token;
}
