(ns messenger.client.state-test
  (:require [cljs.test :refer [deftest is]]
            [messenger.client.protocol :as protocol]
            [messenger.client.state :as state]))

(defn- run [s & lines]
  (reduce #(state/apply-event %1 (protocol/parse %2)) s lines))

(def logged-in
  (-> state/initial
      (state/apply-event [:connecting])
      (state/apply-event [:connected])
      (run "OK привет, Вася")))

(deftest login-test
  (is (= :online (:status logged-in)))
  (is (= "Вася" (:nick logged-in)))
  (let [s (-> state/initial
              (state/apply-event [:connected])
              (run "ERR ник Вася уже занят"))]
    (is (= :connected (:status s)))
    (is (= "ник Вася уже занят" (:error s)))))

(deftest closed-test
  (is (= "сервер недоступен"
         (:error (-> state/initial (state/apply-event [:connecting]) (state/apply-event [:closed])))))
  (is (= "соединение потеряно" (:error (state/apply-event logged-in [:closed]))))
  (is (nil? (:error (-> logged-in (state/apply-event [:logout]) (state/apply-event [:closed])))))
  (is (= :offline (:status (state/apply-event logged-in [:closed])))))

(deftest rooms-test
  (let [s (run logged-in
               "JOIN книги Вася" "OK комната книги создана"
               "JOIN книги Петя"
               "JOIN кино Вася")]
    (is (= "кино" (get-in s [:joined (:current s) :name])))
    (is (= #{"Вася" "Петя"} (get-in s [:joined "книги" :members])))
    (let [s (run s "OK вы уже в комнате книги")]
      (is (= "книги" (:current s))))
    (let [s (run s "LEAVE книги Петя")]
      (is (= #{"Вася"} (get-in s [:joined "книги" :members]))))
    (let [s (run s "LEAVE кино Вася")]
      (is (nil? (:current s)))
      (is (= ["книги"] (keys (:joined s)))))
    (is (= ["Вася" "Маша"] (:online (run s "ONLINE Вася Маша"))))
    (is (= ["книги" "кино"] (:rooms (run s "ROOMS книги кино"))))
    (is (= #{"Вася" "Маша"} (get-in (run s "USERS книги Вася Маша") [:joined "книги" :members])))
    (is (= s (run s "JOIN чужая Петя")))))

(deftest messages-test
  (let [s (run logged-in "JOIN книги Вася" "MSG книги Петя: привет" "MSG книги Вася: и тебе")]
    (is (= [{:from "Петя" :text "привет"} {:from "Вася" :text "и тебе"}]
           (get-in s [:joined "книги" :messages])))
    (let [s (run s "HIST книги Маша: старое" "HIST книги Петя: привет" "HIST книги Вася: и тебе"
                 "OK сообщений: 3")]
      (is (= ["старое" "привет" "и тебе"] (map :text (get-in s [:joined "книги" :messages]))))
      (is (= {} (:history s))))
    (is (= s (run s "MSG чужая Петя: привет")))))

(deftest pm-test
  (let [s (run logged-in "PM Петя Вася: как дела?" "PM Вася Петя: норм")]
    (is (= [{:from "Петя" :text "как дела?"} {:from "Вася" :text "норм"}]
           (get-in s [:dialogs "петя" :messages]))))
  (is (= {:nick "Маша" :messages []}
         (get-in (state/apply-event logged-in [:open-dialog "Маша"]) [:dialogs "маша"]))))

(deftest notices-test
  (let [s (run logged-in "ERR вы не в комнате" "OK пока")]
    (is (= [{:type :err :text "вы не в комнате"} {:type :ok :text "пока"}] (:notices s))))
  (is (= state/notices-limit
         (count (:notices (apply run logged-in (repeat 50 "ERR нет")))))))

(deftest requests-test
  (is (= ["список комнат" "кто онлайн"] (state/requests logged-in [:ok "привет, Вася"])))
  (is (= ["кто в комнате" "покажи историю" "список комнат"]
         (state/requests logged-in [:join "книги" "Вася"])))
  (is (= [] (state/requests logged-in [:join "книги" "Петя"])))
  (is (= ["кто в комнате" "покажи историю"]
         (state/requests logged-in [:ok "вы уже в комнате книги"])))
  (is (= [] (state/requests logged-in [:msg "книги" "Петя" "привет"]))))
