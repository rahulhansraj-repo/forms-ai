package com.formsai.config;

import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import com.formsai.auth.AuthInterceptor;
import com.formsai.auth.CurrentUserResolver;
import com.formsai.common.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    static final List<String> API_PREFIXES =
            List.of("/auth", "/conversations", "/drafts", "/integrations", "/google-forms", "/sheets");

    private final AppProperties properties;
    private final OriginGuard originGuard;
    private final AuthInterceptor authInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;
    private final CurrentUserResolver currentUserResolver;

    public WebConfig(AppProperties properties, OriginGuard originGuard, AuthInterceptor authInterceptor,
                     RateLimitInterceptor rateLimitInterceptor, CurrentUserResolver currentUserResolver) {
        this.properties = properties;
        this.originGuard = originGuard;
        this.authInterceptor = authInterceptor;
        this.rateLimitInterceptor = rateLimitInterceptor;
        this.currentUserResolver = currentUserResolver;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(originGuard);
        registry.addInterceptor(authInterceptor)
                .addPathPatterns(API_PREFIXES.stream().map(prefix -> prefix + "/**").toList())
                .excludePathPatterns("/auth/signup", "/auth/login", "/auth/logout");
        registry.addInterceptor(rateLimitInterceptor);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserResolver);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (!hasBuiltFrontend()) {
            return;
        }
        String location = Path.of(properties.frontendDistDirectory()).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(location + "assets/")
                .setCacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic());
        registry.addResourceHandler("/**")
                .addResourceLocations(location)
                .setCacheControl(CacheControl.noCache())
                .resourceChain(false)
                .addResolver(new SinglePageAppResolver());
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        if (hasBuiltFrontend()) {
            registry.addViewController("/").setViewName("forward:/index.html");
        }
    }

    private boolean hasBuiltFrontend() {
        String directory = properties.frontendDistDirectory();
        return directory != null && !directory.isBlank() && Files.exists(Path.of(directory, "index.html"));
    }

    @Bean
    Jackson2ObjectMapperBuilderCustomizer jsonFormat() {
        return builder -> builder
                .modulesToInstall(Json.timestampModule())
                .postConfigurer(mapper -> {
                    var textCoercion = mapper.coercionConfigFor(LogicalType.Textual);
                    for (CoercionInputShape shape : List.of(
                            CoercionInputShape.Integer, CoercionInputShape.Float, CoercionInputShape.Boolean)) {
                        textCoercion.setCoercion(shape, CoercionAction.Fail);
                    }
                });
    }

    @Bean
    WebServerFactoryCustomizer<TomcatServletWebServerFactory> proxyHeaders() {
        return factory -> {
            if (properties.trustProxy()) {
                factory.addEngineValves(new org.apache.catalina.valves.RemoteIpValve());
            }
        };
    }

    private static final class SinglePageAppResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource resource = super.getResource(resourcePath, location);
            if (resource != null || isApiPath("/" + resourcePath)) {
                return resource;
            }
            return location.createRelative("index.html");
        }

        private boolean isApiPath(String path) {
            return API_PREFIXES.stream().anyMatch(prefix -> path.equals(prefix) || path.startsWith(prefix + "/"));
        }
    }
}
