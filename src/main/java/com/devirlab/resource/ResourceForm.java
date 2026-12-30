package com.devirlab.resource;

import com.devirlab.domain.ExternalResource;
import com.devirlab.domain.ResourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Pattern;

/** US-13: title, URL and type are all required. */
public record ResourceForm(
        @NotBlank @Size(max = ExternalResource.TITLE_MAX) String title,
        @NotBlank @Size(max = ExternalResource.URL_MAX) String url,
        @NotNull ResourceType resourceType) {

    /** Host names that java.net.URI does not recognize: with Turkish letters (öğrenci.example.com) or an underscore. */
    private static final Pattern OTHER_HOST =
            Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*(\\.[\\p{L}\\p{N}][\\p{L}\\p{N}_-]*)*(:\\d{1,5})?");

    public ResourceForm {
        title = title == null ? "" : title.strip();
        url = url == null ? "" : url.strip();
    }

    static ResourceForm empty() {
        return new ResourceForm("", "", null);
    }

    static ResourceForm from(ExternalResource resource) {
        return new ResourceForm(resource.getTitle(), resource.getUrl(), resource.getResourceType());
    }

    /** Only complete http/https addresses are accepted, so a link can never run a script (javascript:...). */
    boolean hasWebAddress() {
        try {
            URI uri = new URI(url);
            return ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    && uri.getUserInfo() == null
                    && (uri.getHost() != null
                        || uri.getAuthority() != null && OTHER_HOST.matcher(uri.getAuthority()).matches());
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
