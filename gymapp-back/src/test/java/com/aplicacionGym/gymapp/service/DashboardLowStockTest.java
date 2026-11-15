package com.aplicacionGym.gymapp.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import com.aplicacionGym.gymapp.entity.Product;
import com.aplicacionGym.gymapp.repository.ProductRepository;

/**
 * Spec 0017 (BUG-23): un producto tiene stock bajo cuando le quedan 5 unidades o menos, la misma regla
 * que el Inventario marca en rojo. El KPI contaba solo {@code stock < 5}.
 */
@DataJpaTest
@Import({ DashboardService.class, DashboardLowStockTest.FixedClock.class })
class DashboardLowStockTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-10-01T01:00:00Z"), ZoneId.of("America/Argentina/Buenos_Aires"));
        }
    }

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private DashboardService dashboardService;

    private void producto(String nombre, int stock) {
        Product product = new Product();
        product.setProductName(nombre);
        product.setPrice(1000);
        product.setStock(stock);
        productRepository.save(product);
    }

    @Test
    @DisplayName("AC-0017-01: con stock 4, 5 y 6 el KPI de stock bajo cuenta 2 productos")
    void ac_0017_01_elStockBajoIncluyeLosProductosConCincoUnidades() {
        producto("Proteina", 4);
        producto("Creatina", 5);
        producto("Barrita", 6);

        assertThat(dashboardService.getDashboardStats().getLowStockCount()).isEqualTo(2);
    }
}
