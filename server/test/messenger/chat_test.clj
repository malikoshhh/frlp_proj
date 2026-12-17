(ns messenger.chat-test
  (:require [clojure.test :refer [deftest is testing]]
            [messenger.chat :as chat]))

(defn- world-with [& nicks]
  (let [w (chat/make-world)]
    (doseq [n nicks] (chat/login w n))
    w))

(defn- reply-type [result]
  (first (:reply result)))

(deftest login-test
  (let [w (chat/make-world)]
    (is (= [:ok "привет, Вася"] (:reply (chat/login w "Вася"))))
    (testing "ник занят без учёта регистра"
      (is (= :err (reply-type (chat/login w "вАСЯ")))))
    (testing "кривые ники"
      (is (= :err (reply-type (chat/login w "два слова"))))
      (is (= :err (reply-type (chat/login w ""))))
      (is (= :err (reply-type (chat/login w (apply str (repeat 21 "a")))))))
    (is (= [:online "Вася"] (:reply (chat/online w))))))

(deftest rooms-test
  (let [w (world-with "Вася" "Петя")]
    (testing "создатель сразу в комнате"
      (let [r (chat/create-room w "Вася" "книги")]
        (is (= :ok (reply-type r)))
        (is (= [{:to #{"вася"} :event [:join "книги" "Вася"]}] (:events r)))))
    (is (= :err (reply-type (chat/create-room w "Петя" "Книги"))))
    (is (= :err (reply-type (chat/join-room w "Петя" "кино"))))
    (testing "JOIN получают все участники"
      (let [r (chat/join-room w "Петя" "книги")]
        (is (= #{"вася" "петя"} (:to (first (:events r)))))))
    (is (= [:users "книги" "Вася" "Петя"] (:reply (chat/who-in-room w "Петя"))))
    (is (= [:rooms "книги"] (:reply (chat/room-list w))))
    (testing "выход из комнаты"
      (let [r (chat/leave-room w "Петя")]
        (is (= [:leave "книги" "Петя"] (:event (first (:events r)))))
        (is (= #{"вася" "петя"} (:to (first (:events r))))))
      (is (= :err (reply-type (chat/leave-room w "Петя"))))
      (is (= [:users "книги" "Вася"] (:reply (chat/who-in-room w "Вася" "книги")))))))

(deftest messages-test
  (let [w (world-with "Вася" "Петя" "Маша")]
    (chat/create-room w "Вася" "книги")
    (chat/join-room w "Петя" "книги")
    (testing "сообщение в текущую комнату"
      (let [r (chat/say w "Петя" "  привет  ")]
        (is (nil? (:reply r)))
        (is (= {:to #{"вася" "петя"} :event [:msg "книги" "Петя" "привет"]}
               (first (:events r))))))
    (is (= :err (reply-type (chat/say w "Маша" "книги" "можно?"))))
    (is (= :err (reply-type (chat/say w "Маша" "эй"))))
    (is (= :err (reply-type (chat/say w "Вася" "   "))))
    (testing "личные"
      (is (= {:to #{"маша" "вася"} :event [:pm "Маша" "Вася" "привет"]}
             (first (:events (chat/private-message w "маша" "ВАСЯ" "привет")))))
      (is (= :err (reply-type (chat/private-message w "Маша" "Коля" "ау")))))
    (testing "история"
      (chat/say w "Вася" "книги" "как дела")
      (let [[t room msgs] (:reply (chat/room-history w "Вася"))]
        (is (= [:hist "книги"] [t room]))
        (is (= [["Петя" "привет"] ["Вася" "как дела"]]
               (map (juxt :from :text) msgs))))
      (is (= 1 (count (last (:reply (chat/room-history w "Вася" nil 1))))))
      (is (= :err (reply-type (chat/room-history w "Маша" "книги" 20)))))))

(deftest history-limit-test
  (let [w (world-with "Вася")]
    (chat/create-room w "Вася" "флуд")
    (dotimes [i (+ chat/history-limit 50)]
      (chat/say w "Вася" (str i)))
    (let [msgs (last (:reply (chat/room-history w "Вася" nil 1000)))]
      (is (= chat/history-limit (count msgs)))
      (is (= "50" (:text (first msgs)))))))

(deftest logout-test
  (let [w (world-with "Вася" "Петя")]
    (chat/create-room w "Вася" "книги")
    (chat/create-room w "Вася" "кино")
    (chat/join-room w "Петя" "книги")
    (let [r (chat/logout w "Вася")]
      (is (= [:ok "пока"] (:reply r)))
      (is (= #{[:leave "книги" "Вася"] [:leave "кино" "Вася"]}
             (set (map :event (:events r))))))
    (is (= [:online "Петя"] (:reply (chat/online w))))
    (is (= [:users "книги" "Петя"] (:reply (chat/who-in-room w "Петя"))))
    (is (= :ok (reply-type (chat/login w "Вася"))))))

(defn- run-parallel [n f]
  (->> (range n)
       (mapv #(future (f %)))
       (mapv deref)))

(deftest concurrent-login-test
  (let [w (chat/make-world)
        results (run-parallel 32 (fn [_] (chat/login w "Вася")))]
    (is (= 1 (count (filter #(= :ok (reply-type %)) results))))))

(deftest concurrent-chat-test
  (let [w (chat/make-world)
        nicks (mapv #(str "user" %) (range 40))]
    (chat/login w "admin")
    (chat/create-room w "admin" "общая")
    (run-parallel 40 (fn [i]
                       (let [nick (nicks i)]
                         (chat/login w nick)
                         (chat/join-room w nick "общая")
                         (dotimes [j 5]
                           (chat/say w nick (str "msg" j))))))
    (let [[_ _ & members] (:reply (chat/who-in-room w "admin"))
          msgs (last (:reply (chat/room-history w "admin" nil 1000)))]
      (is (= 41 (count members)))
      (is (= 200 (count msgs)))
      (is (every? #(= 5 %) (vals (frequencies (map :from msgs))))))))
