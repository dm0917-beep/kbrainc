package com.kbrainc.homepage.content;

import com.kbrainc.homepage.common.HttpUrl;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 주요 고객사 */
@Entity
public class Client {

    public record Input(@NotBlank @Size(max = 100) String name, @NotNull @HttpUrl String logoUrl,
                        boolean visible, int sortOrder) {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String logoUrl;
    private boolean visible;
    private int sortOrder;

    protected Client() {
    }

    Client(Input input) {
        apply(input);
    }

    void apply(Input input) {
        name = input.name();
        logoUrl = input.logoUrl();
        visible = input.visible();
        sortOrder = input.sortOrder();
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLogoUrl() {
        return logoUrl;
    }

    public boolean isVisible() {
        return visible;
    }

    public int getSortOrder() {
        return sortOrder;
    }
}
