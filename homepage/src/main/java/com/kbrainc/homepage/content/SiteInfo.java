package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.HttpUrl;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 하단에 표시하는 회사 정보. 한 행만 있다. */
@Entity
public class SiteInfo {

    static final int ID = 1;

    public record Values(@Size(max = 300) String address, @Size(max = 30) String phone,
                         @Email @Size(max = 254) String email, @HttpUrl String brochureUrl) {
    }

    @Id
    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer id;

    private String address;
    private String phone;
    private String email;
    private String brochureUrl;

    protected SiteInfo() {
    }

    void apply(Values values) {
        address = values.address();
        phone = values.phone();
        email = values.email();
        brochureUrl = values.brochureUrl();
    }

    Values values() {
        return new Values(address, phone, email, brochureUrl);
    }
}
