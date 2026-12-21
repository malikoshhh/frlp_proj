(ns messenger.client.views
  (:require [clojure.string :as str]
            [reagent.core :as r]
            [messenger.client.commands :as commands]
            [messenger.client.state :as state]
            [messenger.client.store :as store]))

(defonce dialog (r/atom nil))

(defn- open-room! [room]
  (reset! dialog nil)
  (store/select-room! room))

(defn- open-dialog! [nick]
  (store/open-dialog! nick)
  (reset! dialog (state/->key nick)))

(defn- value [e]
  (.. e -target -value))

(defn- login-screen []
  (let [nick (r/atom "")]
    (fn [{:keys [status error]}]
      (let [ok? (commands/valid-name? @nick)
            busy? (= :connecting status)]
        [:div.login
         [:h1 "Мессенджер"]
         [:form {:on-submit (fn [e]
                              (.preventDefault e)
                              (when (and ok? (not busy?))
                                (store/login! @nick)))}
          [:input {:placeholder "ваш ник"
                   :auto-focus true
                   :value @nick
                   :on-change #(reset! nick (value %))}]
          [:button {:type "submit" :disabled (or (not ok?) busy?)}
           (if busy? "подключение..." "войти")]]
         (when (and (seq @nick) (not ok?))
           [:div.hint "одно слово из букв, цифр, _ или -, до 20 символов"])
         (when error
           [:div.error error])]))))

(defn- message-list []
  (let [node (atom nil)
        scroll! (fn [_]
                  (when-let [n @node]
                    (set! (.-scrollTop n) (.-scrollHeight n))))]
    (r/create-class
     {:component-did-mount scroll!
      :component-did-update scroll!
      :reagent-render
      (fn [msgs nick]
        [:div.messages {:ref #(reset! node %)}
         (if (empty? msgs)
           [:p.empty "сообщений пока нет"]
           (for [[i {:keys [from text]}] (map-indexed vector msgs)]
             ^{:key i}
             [:div.message {:class (when (= from nick) "mine")}
              [:span.from from]
              [:span.text text]]))])})))

(defn- message-input []
  (let [text (r/atom "")]
    (fn [placeholder on-send]
      [:form.send {:on-submit (fn [e]
                                (.preventDefault e)
                                (when-not (str/blank? @text)
                                  (on-send (str/trim @text))
                                  (reset! text "")))}
       [:input {:placeholder placeholder
                :value @text
                :on-change #(reset! text (value %))}]
       [:button {:type "submit"} "отправить"]])))

(defn- room-view [{:keys [joined current nick]}]
  (if-let [{room :name :keys [members messages]} (get joined current)]
    [:div.chat
     [:header
      [:h2 room]
      [:span.members (str/join ", " (sort members))]
      [:button {:on-click #(store/leave-room! room)} "выйти из комнаты"]]
     [message-list messages nick]
     [message-input (str "сообщение в " room) #(store/say! room %)]]
    [:div.placeholder "выберите комнату слева"]))

(defn- dialog-view [{:keys [dialogs nick]}]
  (let [{peer :nick :keys [messages]} (get dialogs @dialog)]
    [:div.chat
     [:header
      [:h2 "лично: " peer]
      [:button {:on-click #(reset! dialog nil)} "закрыть"]]
     [message-list messages nick]
     [message-input (str "сообщение для " peer) #(store/pm! peer %)]]))

(defn- server-panel [{:keys [notices]}]
  [:aside.server
   [:h3 "Сервер"]
   [:div.notices
    (for [[i {:keys [type text]}] (map-indexed vector (reverse notices))]
      ^{:key i}
      [:div.notice {:class (name type)} text])]
   [message-input "команда, например: помощь" store/send!]])

(defn- new-room []
  (let [room (r/atom "")]
    (fn []
      (let [ok? (commands/valid-name? @room)]
        [:form.new-room {:on-submit (fn [e]
                                      (.preventDefault e)
                                      (when ok?
                                        (store/create-room! @room)
                                        (reset! room "")))}
         [:input {:placeholder "новая комната"
                  :value @room
                  :on-change #(reset! room (value %))}]
         [:button {:type "submit" :disabled (not ok?)} "+"]]))))

(defn- rooms-block [{:keys [rooms joined current]}]
  [:div.block
   [:h3 "Комнаты"]
   [new-room]
   (if (empty? rooms)
     [:p.empty "комнат пока нет"]
     [:ul
      (for [room rooms
            :let [rk (state/->key room)]]
        ^{:key rk}
        [:li {:class [(when (contains? joined rk) "joined")
                      (when (= rk current) "active")]
              :on-click #(open-room! room)}
         room])])])

(defn- online-block [{:keys [online nick]}]
  [:div.block
   [:h3 "В сети"]
   [:ul
    (for [user online]
      ^{:key user}
      (if (= user nick)
        [:li [:b user " (вы)"]]
        [:li {:on-click #(open-dialog! user)} user]))]])

(defn- dialogs-block [{:keys [dialogs]}]
  (when (seq dialogs)
    [:div.block
     [:h3 "Личные"]
     [:ul
      (for [[k {peer :nick}] (sort-by key dialogs)]
        ^{:key k}
        [:li {:class (when (= k @dialog) "active")
              :on-click #(reset! dialog k)}
         peer])]]))

(defn- sidebar [s]
  [:aside.sidebar
   [rooms-block s]
   [dialogs-block s]
   [online-block s]])

(defn- main-screen [{:keys [nick] :as s}]
  [:div.main
   [:header.top
    [:span.title "Мессенджер"]
    [:span.me nick]
    [:button {:on-click (fn []
                          (reset! dialog nil)
                          (store/logout!))}
     "выйти"]]
   [:div.layout
    [sidebar s]
    [:section.content
     (if @dialog
       [dialog-view s]
       [room-view s])]
    [server-panel s]]])

(defn app []
  (let [s @store/app]
    (if (= :online (:status s))
      [main-screen s]
      [login-screen s])))
