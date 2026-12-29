package com.devirlab.e2e;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.time.Duration;

/**
 * Base class of the system tests: starts the whole application on a free port
 * (with the in-memory test database) and a new Chrome for every test.
 * -Dheadless=false shows the browser.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class BaseSeleniumIT {

    @LocalServerPort
    private int port;

    protected WebDriver driver;
    protected WebDriverWait wait;

    @BeforeEach
    void openBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--window-size=1400,1000", "--lang=tr");
        if (Boolean.parseBoolean(System.getProperty("headless", "true"))) {
            options.addArguments("--headless=new");
        }
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
    }

    @AfterEach
    void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    protected void open(String path) {
        driver.get("http://localhost:" + port + path);
    }

    protected WebElement element(String css) {
        return driver.findElement(By.cssSelector(css));
    }

    protected void select(String css, String value) {
        new Select(element(css)).selectByValue(value);
    }

    protected long visibleCards() {
        return driver.findElements(By.cssSelector("#card-grid .gallery-card")).stream()
                .filter(WebElement::isDisplayed)
                .count();
    }

    /** Waits until the page shows exactly this many project cards. */
    protected void waitForCards(long expected) {
        wait.until(browser -> visibleCards() == expected);
    }
}
