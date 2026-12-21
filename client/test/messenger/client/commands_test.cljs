(ns messenger.client.commands-test
  (:require [cljs.test :refer [deftest is are]]
            [messenger.client.commands :as commands]))

(deftest build-test
  (is (= "войти как Вася" (commands/login " Вася ")))
  (is (= "создать комнату книги" (commands/create-room "книги")))
  (is (= "зайти в комнату книги" (commands/join-room "книги")))
  (is (= "написать в книги: привет" (commands/say "книги" "привет")))
  (is (= "лично Петя: как дела?" (commands/pm "Петя" "как дела?"))))

(deftest valid-name-test
  (are [s ok] (= ok (commands/valid-name? s))
    "Вася" true
    "user_1" true
    "две части" false
    "" false
    "абвгдеёжзийклмнопрсту" false))
