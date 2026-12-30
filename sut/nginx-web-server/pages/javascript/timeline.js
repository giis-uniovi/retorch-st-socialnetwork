function applyPostToCard(els, i, post_json) {
    if (i === els.cards.length - 1) {
        document.getElementById("card-block").appendChild(els.cards[i].cloneNode(true));
    }
    els.cards[i].style.display = "block";
    renderPostText(els.texts[i], post_json["text"]);
    els.times[i].innerText = getTime(post_json["timestamp"]);
    els.creators[i].innerText = post_json["creator"]["username"];
    for (const media of post_json["media"]) {
        els.images[i].src = globalThis.location.protocol + "//" + globalThis.location.hostname +
            ":8081/get-media/?filename=" + media["media_id"] + "." + media["media_type"];
    }
}

function renderPosts(resp_json, els) {
    let validPost = 0;
    for (let i = 0; i < resp_json.length; i++) {
        applyPostToCard(els, i, resp_json[i]);
        validPost += 1;
    }
    if (validPost === 0) {
        document.getElementById("card-block").appendChild(els.cards[0].cloneNode(true));
        els.cards[0].style.display = "block";
        els.texts[0].style.fontSize = "x-large";
        els.footer[0].style.display = "none";
    }
}

function handleUnauthorized() {
    console.log("unauthorized user login");
    globalThis.location.href = globalThis.location.origin + "/index.html";
    localStorage.clear();
}

function showTimeline(type) {
    const start = 0;
    const stop = 100;
    const url = globalThis.location.origin + '/api/' + type + '/read';
    // stored before the request: leaving the page while it is pending must not lose the user name
    if (localStorage.getItem("username") == null) {
        localStorage.setItem("username", new URL(location.href).searchParams.get("username"));
    }
    const Http = new XMLHttpRequest();
    Http.open("GET", url + "?start=" + start + "&stop=" + stop, true);
    Http.onreadystatechange = function () {
        if (this.readyState === 2 && this.status === 401) {
            handleUnauthorized();
        } else if (this.readyState === 4 && this.status === 200) {
            if (type === "user-timeline") {
                document.getElementById("mentioned_user").innerText = localStorage.getItem("username");
            }
            showUsername();
            renderPosts(JSON.parse(Http.responseText), collectPostElements());
        }
    };
    Http.send(null);
}

function collectPostElements() {
    return {
        cards:    document.getElementsByClassName("post-card"),
        texts:    document.getElementsByClassName("post-text"),
        times:    document.getElementsByClassName("post-time"),
        creators: document.getElementsByClassName("post-creator"),
        images:   document.getElementsByClassName("post-img"),
        footer:   document.getElementsByClassName("post-footer"),
    };
}

function renderMentionedPosts(resp_json, mentioned_user, els) {
    let validPost = 0;
    for (let i = 0; i < resp_json.length; i++) {
        const post_json = resp_json[i];
        if (post_json["creator"]["username"].localeCompare(mentioned_user) !== 0) {
            continue;
        }
        applyPostToCard(els, i, post_json);
        validPost += 1;
    }
    if (validPost === 0) {
        document.getElementById("card-block").appendChild(els.cards[0].cloneNode(true));
        els.cards[0].style.display = "block";
        els.texts[0].innerHTML = "The user has not post since you followed!";
        els.texts[0].style.fontSize = "x-large";
        els.footer[0].style.display = "none";
    }
}

function show_Mentioned_User_Timeline(mentioned_user) {
    const url = globalThis.location.origin + '/api/home-timeline/read';
    const Http = new XMLHttpRequest();
    Http.open("GET", url + "?start=0&stop=100", true);
    Http.onreadystatechange = function () {
        if (this.readyState === 2 && this.status === 401) {
            handleUnauthorized();
        } else if (this.readyState === 4 && this.status === 200) {
            document.getElementById("mentioned_user").innerText = mentioned_user;
            showUsername();
            renderMentionedPosts(JSON.parse(Http.responseText), mentioned_user, collectPostElements());
        }
    };
    Http.send(null);
}

// showUsername is defined in utils.js

function getTime(time) {
    const date = new Date(Number(time));
    const hour = ("0" + date.getHours()).slice(-2);
    const min = ("0" + date.getMinutes()).slice(-2);
    return hour + ':' + min + ' ' + date.toDateString();
}

// The text is user input: it is added as text nodes, never parsed as HTML. Only @mentions become links.
function renderPostText(element, text) {
    element.textContent = "";
    // splitting with two capture groups yields: text, separator, mentioned name, text, ...
    const parts = text.split(/(^|\s)@(\w+)/);
    for (let i = 0; i < parts.length; i += 3) {
        element.append(parts[i]);
        if (i + 2 < parts.length) {
            const link = document.createElement("a");
            link.setAttribute("href", "profile.html?username=" + parts[i + 2]);
            link.textContent = "@" + parts[i + 2];
            element.append(parts[i + 1], link);
        }
    }
}


function logout() {
    localStorage.clear();
    document.cookie = "login_token=;";
    globalThis.location.reload();
}
