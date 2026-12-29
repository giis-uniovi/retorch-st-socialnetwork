package giis.socialnetwork.e2e.functional.utils;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

public class Waiter {

    private final WebDriverWait genericWaiter;
    private final WebDriverWait navWaiter;

    public Waiter(WebDriver driver, int waitSeconds, int navWaitSeconds) {
        genericWaiter = new WebDriverWait(driver, Duration.ofSeconds(waitSeconds));
        navWaiter = new WebDriverWait(driver, Duration.ofSeconds(navWaitSeconds));
    }

    /** Waits with the default (short) timeout. */
    public void waitUntil(ExpectedCondition<?> condition, String errorMessage) {until(genericWaiter, condition, errorMessage);}
    /** Waits with the longer navigation timeout. */
    public void navWaitUntil(ExpectedCondition<?> condition, String errorMessage) {until(navWaiter, condition, errorMessage);}

    private static void until(WebDriverWait waiter, ExpectedCondition<?> condition, String errorMessage) {
        waiter.withMessage(errorMessage + " [" + condition + "]").until(condition);
    }
}
