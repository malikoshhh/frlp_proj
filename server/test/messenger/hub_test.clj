(ns messenger.hub-test
  (:require [clojure.test :refer [deftest is]]
            [messenger.hub :as hub])
  (:import (java.util.concurrent LinkedBlockingQueue TimeUnit)))

(defn- client [h id]
  (let [q (LinkedBlockingQueue.)]
    (hub/connect! h id {:write #(.put q %) :close #(.put q :closed)})
    q))

(defn- lines [q n]
  (vec (repeatedly n #(.poll q 2 TimeUnit/SECONDS))))

(defn- silent? [q]
  (nil? (.poll q 200 TimeUnit/MILLISECONDS)))

(deftest chat-test
  (let [h (hub/make-hub)
        [vasya petya masha] (map #(client h %) [1 2 3])]
    (hub/handle-line! h 1 "войти как Вася")
    (hub/handle-line! h 2 "войти как Петя")
    (hub/handle-line! h 3 "войти как Маша")
    (is (= ["OK привет, Вася"] (lines vasya 1)))
    (lines petya 1)
    (lines masha 1)

    (hub/handle-line! h 1 "создать комнату книги")
    (is (= ["JOIN книги Вася" "OK комната книги создана"] (lines vasya 2)))
    (hub/handle-line! h 2 "зайти в комнату книги")
    (is (= ["JOIN книги Петя" "OK вы в комнате книги"] (lines petya 2)))
    (is (= ["JOIN книги Петя"] (lines vasya 1)))

    (hub/handle-line! h 2 "всем привет")
    (is (= ["MSG книги Петя: всем привет"] (lines vasya 1)))
    (is (= ["MSG книги Петя: всем привет"] (lines petya 1)))
    (is (silent? masha))

    (hub/handle-line! h 3 "лично Вася: привет")
    (is (= ["PM Маша Вася: привет"] (lines masha 1)))
    (is (= ["PM Маша Вася: привет"] (lines vasya 1)))

    (hub/handle-line! h 1 "выйти")
    (is (= ["LEAVE книги Вася" "OK пока" :closed] (lines vasya 3)))
    (is (= ["LEAVE книги Вася"] (lines petya 1)))

    (hub/disconnect! h 2)
    (hub/handle-line! h 3 "кто онлайн")
    (is (= ["ONLINE Маша"] (lines masha 1)))))
