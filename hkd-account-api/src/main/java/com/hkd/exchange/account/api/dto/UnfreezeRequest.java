package com.hkd.exchange.account.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 资金解冻请求
 *
 * @author HKD Exchange
 */
@Data
public class UnfreezeRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 业务ID（幂等性） */
    @NotBlank(message = "业务ID不能为空")
    private String businessId;

    /** 用户ID */
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 币种 */
    @NotBlank(message = "币种不能为空")
    private String currency;

    /** 解冻金额 */
    @NotNull(message = "解冻金额不能为空")
    @DecimalMin(value = "0.00000001", message = "解冻金额必须大于0")
    private BigDecimal amount;

    /** 备注 */
    private String remark;
}
