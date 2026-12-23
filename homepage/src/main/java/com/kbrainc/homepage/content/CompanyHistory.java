package com.kbrainc.homepage.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 걸어온길 */
@Entity
public class CompanyHistory {

    public record Input(@NotNull @Min(1990) @Max(2100) Integer year, @Min(1) @Max(12) Integer month,
                        @NotBlank @Size(max = 500) String content, int sortOrder) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "history_year")
    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer year;

    @Column(name = "history_month")
    @JdbcTypeCode(SqlTypes.TINYINT)
    private Integer month;

    private String content;
    private int sortOrder;

    protected CompanyHistory() {
    }

    CompanyHistory(Input input) {
        apply(input);
    }

    void apply(Input input) {
        year = input.year();
        month = input.month();
        content = input.content();
        sortOrder = input.sortOrder();
    }

    public Long getId() {
        return id;
    }

    public Integer getYear() {
        return year;
    }

    public Integer getMonth() {
        return month;
    }

    public String getContent() {
        return content;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
