(ns messenger.client.views
  (:require [reagent.core :as r]
            [messenger.client.commands :as commands]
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

(defn- main-screen [{:keys [nick]}]
  [:div.main
   [:header.top
    [:span.title "Мессенджер"]
    [:span.me nick]
    [:button {:on-click #(store/logout!)} "выйти"]]])

(defn app []
  (let [s @store/app]
    (if (= :online (:status s))
      [main-screen s]
      [login-screen s])))
