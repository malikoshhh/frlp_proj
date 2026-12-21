(ns messenger.client.views
  (:require [reagent.core :as r]
            [messenger.client.commands :as commands]
            [messenger.client.state :as state]
            [messenger.client.store :as store]))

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

(defn- rooms-block [{:keys [rooms joined current]}]
  [:div.block
   [:h3 "Комнаты"]
   (if (empty? rooms)
     [:p.empty "комнат пока нет"]
     [:ul
      (for [room rooms
            :let [rk (state/->key room)]]
        ^{:key rk}
        [:li {:class [(when (contains? joined rk) "joined")
                      (when (= rk current) "active")]
              :on-click #(store/select-room! room)}
         room])])])

(defn- online-block [{:keys [online nick]}]
  [:div.block
   [:h3 "В сети"]
   [:ul
    (for [user online]
      ^{:key user}
      [:li (if (= user nick) [:b user " (вы)"] user)])]])

(defn- sidebar [s]
  [:aside.sidebar
   [rooms-block s]
   [online-block s]])

(defn- main-screen [{:keys [nick] :as s}]
  [:div.main
   [:header.top
    [:span.title "Мессенджер"]
    [:span.me nick]
    [:button {:on-click #(store/logout!)} "выйти"]]
   [:div.layout
    [sidebar s]]])

(defn app []
  (let [s @store/app]
    (if (= :online (:status s))
      [main-screen s]
      [login-screen s])))
