package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.HttpUrl;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 수행실적 */
@Entity
public class ProjectReference {

    /** endYear가 없으면 진행 중인 사업이다. */
    public record Input(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 100) String clientName,
            @NotBlank @Size(max = 50) String category,
            @NotNull @Min(1990) @Max(2100) Integer startYear,
            @Min(1990) @Max(2100) Integer endYear,
            @HttpUrl String imageUrl,
            boolean featured,
            boolean visible,
            int sortOrder) {

        @AssertTrue(message = "종료 연도는 시작 연도보다 빠를 수 없습니다.")
        boolean isPeriodValid() {
            return startYear == null || endYear == null || endYear >= startYear;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;
    private String clientName;
    private String category;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer startYear;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private Integer endYear;

    private String imageUrl;
    private boolean featured;
    private boolean visible;
    private int sortOrder;

    protected ProjectReference() {
    }

    ProjectReference(Input input) {
        apply(input);
    }

    void apply(Input input) {
        title = input.title();
        clientName = input.clientName();
        category = input.category();
        startYear = input.startYear();
        endYear = input.endYear();
        imageUrl = input.imageUrl();
        featured = input.featured();
        visible = input.visible();
        sortOrder = input.sortOrder();
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getClientName() {
        return clientName;
    }

    public String getCategory() {
        return category;
    }

    public Integer getStartYear() {
        return startYear;
    }

    public Integer getEndYear() {
        return endYear;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public boolean isFeatured() {
        return featured;
    }

    public boolean isVisible() {
        return visible;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
