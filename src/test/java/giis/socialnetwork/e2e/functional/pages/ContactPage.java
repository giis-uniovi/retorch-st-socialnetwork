package giis.socialnetwork.e2e.functional.pages;

import giis.socialnetwork.e2e.functional.utils.Waiter;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

import java.util.ArrayList;
import java.util.List;

public class ContactPage extends BasePage {

    private static final By FOLLOWER_LIST = By.id("follower-list");
    private static final By FOLLOWEE_LIST = By.id("followee-list");
    private static final By FOLLOW_INPUT = By.id("followee-name");
    private static final By FOLLOW_SUBMIT = By.cssSelector("#follow-form input[type='submit']");
    private static final By UNFOLLOW_INPUT = By.id("unfollow-followee-name");
    private static final By UNFOLLOW_SUBMIT = By.cssSelector("#unfollow-form input[type='submit']");
    // contact.js copies the logged-in user name into this hidden field, after the forms are already rendered
    private static final By USER_NAME_FILLED = By.cssSelector("#unfollow-user-name[value]:not([value='null'])");
    private static final By FOLLOWEE_IDS = By.cssSelector("#followee-list .followee-id");

    public ContactPage(WebDriver driver, Waiter waiter, String sutUrl) {
        super(driver, waiter, sutUrl);
    }

    @Override
    protected By loadedMarker() {return By.id("followee-name");}

    @Override
    public void waitUntilLoaded() {
        super.waitUntilLoaded();
        waiter.navWaitUntil(ExpectedConditions.presenceOfElementLocated(USER_NAME_FILLED),
                "Contact forms did not receive the user name");
    }

    public boolean isFollowerListDisplayed() {return isPresent(FOLLOWER_LIST);}
    public boolean isFolloweeListDisplayed() {return isPresent(FOLLOWEE_LIST);}

    /** Submits a follow/unfollow form and waits for the redirect; no re-navigation, it would race the in-flight POST. */
    private ContactPage submitFollowForm(By input, By submit, String username) {
        fill(input, username);
        WebElement beforeSubmit = driver.findElement(input);
        click(submit);
        waiter.navWaitUntil(ExpectedConditions.stalenessOf(beforeSubmit), "Page not reloaded after submitting");
        waitUntilLoaded();
        return this;
    }

    public ContactPage followUser(String username) {return submitFollowForm(FOLLOW_INPUT, FOLLOW_SUBMIT, username);}
    public ContactPage unfollowUser(String username) {return submitFollowForm(UNFOLLOW_INPUT, UNFOLLOW_SUBMIT, username);}

    /*** Waits (with the longer navigation timeout) for the asynchronous get-followee XHR to render.*/
    public void waitForFolloweeCount(int expected) {
        waiter.navWaitUntil(d -> followeeCount() == expected,
                "Followee list did not reach " + expected + " entries");
    }

    public int followeeCount() {
        return followeeIds().size();
    }

    /*** Numeric ids of the followees rendered by get-followee.js, in page order.*/
    public List<String> followeeIds() {
        List<String> ids = new ArrayList<>();
        for (WebElement e : driver.findElements(FOLLOWEE_IDS)) {
            String t = e.getText().trim();
            if (t.matches("\\d+")) {
                ids.add(t);
            }
        }
        return ids;
    }
}
