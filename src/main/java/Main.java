import org.openqa.selenium.By;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import io.github.bonigarcia.wdm.WebDriverManager;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {

    private static final int MAX_RUN_MINUTES = 345;
    private static final boolean TODAY_OFF = false;
    private static final Duration IMPLICIT_WAIT = Duration.ofSeconds(5);
    private static final int SLEEP_MS = 2000;

    public static void main(String[] args) {

        if (TODAY_OFF) {
            return;
        }

        String user = System.getenv("GAME_ID");
        String pass = System.getenv("GAME_PASSWORD");

        if (user == null || user.isEmpty() || pass == null || pass.isEmpty()) {
            throw new RuntimeException("GAME_ID or GAME_PASSWORD not found in GitHub Secrets.");
        }

        WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--disable-extensions");
        options.addArguments("--disable-background-networking");
        options.addArguments("--disable-blink-features=AutomationControlled");
        options.addArguments("--blink-settings=imagesEnabled=false");
        options.addArguments("--window-size=1920,1080");
        options.addArguments("user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");

        Map<String, Object> prefs = new HashMap<>();
        prefs.put("profile.managed_default_content_settings.images", 2);
        options.setExperimentalOption("prefs", prefs);

        WebDriver driver = new ChromeDriver(options);
        Instant startTime = Instant.now();

        try {
            driver.manage().timeouts().implicitlyWait(IMPLICIT_WAIT);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(25));
            driver.manage().timeouts().scriptTimeout(Duration.ofSeconds(15));

            safeGet(driver, "https://elem.cards/login/");
            sleep(SLEEP_MS);

            // Crash-proof login block
            List<WebElement> userInputs = findFast(driver, By.name("plogin"));
            List<WebElement> passInputs = findFast(driver, By.name("ppass"));
            List<WebElement> submitBtns = findFast(driver, By.cssSelector("input[type='submit']"));

            if (!userInputs.isEmpty() && !passInputs.isEmpty() && !submitBtns.isEmpty()) {
                userInputs.get(0).sendKeys(user);
                passInputs.get(0).sendKeys(pass);
                submitBtns.get(0).click();
                sleep(SLEEP_MS);
            } else {
                return;
            }

            // Crash-proof urf.in click with retries
            boolean navigated = false;
            for (int attempt = 1; attempt <= 5; attempt++) {
                List<WebElement> urfinLinks = findFast(driver, By.cssSelector("a.urfin"));
                if (!urfinLinks.isEmpty()) {
                    urfinLinks.get(0).click();
                    navigated = true;
                    sleep(SLEEP_MS);
                    break;
                }
                sleep(SLEEP_MS);
            }

            if (!navigated) {
                return;
            }

            while (true) {
                if (shouldStopNow(startTime)) {
                    break;
                }

                // -------- Collect attack links first --------

                List<String> attackLinks = new ArrayList<>();
                List<WebElement> attack0 = findFast(driver, By.cssSelector("a[href*='attack0']"));
                List<WebElement> attack1 = findFast(driver, By.cssSelector("a[href*='attack1']"));
                List<WebElement> attack2 = findFast(driver, By.cssSelector("a[href*='attack2']"));

                for (WebElement e : attack0) {
                    String href = e.getAttribute("href");
                    if (href != null) attackLinks.add(href);
                }
                for (WebElement e : attack1) {
                    String href = e.getAttribute("href");
                    if (href != null) attackLinks.add(href);
                }
                for (WebElement e : attack2) {
                    String href = e.getAttribute("href");
                    if (href != null) attackLinks.add(href);
                }

                // -------- Visit each attack --------

                for (String link : attackLinks) {
                    try {
                        safeGet(driver, link);
                        sleep(SLEEP_MS);
                    } catch (Exception ignored) {
                    }
                }

                // -------- Attack button --------

                List<WebElement> attackBtn = findFast(driver, By.xpath("//span[text()='Attack']"));
                if (!attackBtn.isEmpty()) {
                    try {
                        attackBtn.get(0).click();
                        sleep(SLEEP_MS);
                    } catch (Exception ignored) {
                    }
                }

                // -------- Gold attack --------

                List<WebElement> goldAttack = findFast(driver, By.xpath("//span[contains(text(),'Attack now for')]"));
                if (!goldAttack.isEmpty()) {
                    try {
                        String text = goldAttack.get(0).getText();
                        String number = text.replaceAll("[^0-9]", "");

                        if (!number.isEmpty()) {
                            int cost = Integer.parseInt(number);

                            if (cost <= 10) {
                                goldAttack.get(0).click();
                                sleep(SLEEP_MS);

                                List<WebElement> yes = findFast(driver, By.xpath("//span[text()='Yes!']"));
                                if (!yes.isEmpty()) {
                                    yes.get(0).click();
                                }
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }

                // -------- Next button --------

                List<WebElement> nextBtn = findFast(driver, By.xpath("//span[text()='Next']"));
                if (!nextBtn.isEmpty()) {
                    try {
                        nextBtn.get(0).click();
                        sleep(SLEEP_MS);
                    } catch (Exception ignored) {
                    }
                }

                if (shouldStopNow(startTime)) {
                    break;
                }

                sleep(SLEEP_MS);
                safeRefresh(driver);
            }

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (driver != null) {
                driver.quit();
            }
        }
    }

    private static List<WebElement> findFast(WebDriver driver, By locator) {
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        try {
            return driver.findElements(locator);
        } finally {
            driver.manage().timeouts().implicitlyWait(IMPLICIT_WAIT);
        }
    }

    private static void safeGet(WebDriver driver, String url) {
        try {
            driver.get(url);
        } catch (TimeoutException e) {
        }
    }

    private static void safeRefresh(WebDriver driver) {
        try {
            driver.navigate().refresh();
        } catch (TimeoutException e) {
        }
    }

    public static boolean shouldStopNow(Instant startTime) {
        long elapsedMinutes = Duration.between(startTime, Instant.now()).toMinutes();
        return elapsedMinutes >= MAX_RUN_MINUTES;
    }

    public static void sleep(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
