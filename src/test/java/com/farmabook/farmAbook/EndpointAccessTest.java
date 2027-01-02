package com.farmabook.farmAbook;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/** An endpoint that does not know who is asking cannot check whose data it gives. */
class EndpointAccessTest {

    /** The same answer for everybody. Never add one that reads or changes data of a user. */
    private static final Set<String> SAME_FOR_ALL = Set.of(
            "AiController.getStatus",
            "AnimalController.getKinds",
            "AppVersionController.getVersion",
            "CropMetaDataController.getCategories",
            "CropMetaDataController.getCrops",
            "ListingController.getFile",
            "ListingController.suggestPrice",
            "LocationController.getDistricts",
            "LocationController.getStates",
            "LocationController.getSubDistricts",
            "LocationController.getVillages",
            "MandiController.getTrend",
            "ParcelController.getAreaUnits",
            "PasswordResetController.requestCode",
            "PasswordResetController.resetPassword", // needs the code of the user
            "PincodeController.find",
            "PincodeController.getRoad",
            "ProductController.search",
            "RoleController.getSignupRoles",
            "ServiceController.findProviders",
            "ExchangeController.getKinds",
            "ServiceController.getTypes",
            "ShopController.getCategories",
            "ShopController.search",
            "StorageController.getTypes",
            "StorageController.search",
            "UserController.login",
            "UserController.registerUser",
            "WeatherController.getHeavyRain",
            "WeatherController.getWorkWeather");

    @Test
    void everyEndpointLooksAtTheUserOrARole() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<String> open = new TreeSet<>();
        for (var bean : scanner.findCandidateComponents("com.farmabook.farmAbook")) {
            Class<?> controller = Class.forName(bean.getBeanClassName());
            for (Method m : controller.getDeclaredMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(m, RequestMapping.class)
                        || m.isAnnotationPresent(PreAuthorize.class) || controller.isAnnotationPresent(PreAuthorize.class)
                        || Arrays.stream(m.getParameters()).anyMatch(p -> p.isAnnotationPresent(AuthenticationPrincipal.class))) {
                    continue;
                }
                open.add(controller.getSimpleName() + "." + m.getName());
            }
        }
        assertThat(open).isEqualTo(new TreeSet<>(SAME_FOR_ALL));
    }
}
