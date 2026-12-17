(ns messenger.commands-test
  (:require [clojure.test :refer [deftest are]]
            [messenger.commands :as commands]))

(deftest parse-test
  (are [line cmd] (= cmd (commands/parse line))
    "войти как Вася" [:login "Вася"]
    "  ВОЙТИ   как   Вася " [:login "Вася"]
    "выйти" [:logout]
    "создать комнату книги" [:create-room "книги"]
    "зайти в комнату книги" [:join-room "книги"]
    "выйти из комнаты" [:leave-room]
    "написать в книги: привет всем" [:say-room "книги" "привет всем"]
    "лично Петя: как дела?" [:pm "Петя" "как дела?"]
    "выйти бы отсюда" [:say "выйти бы отсюда"]
    "привет" [:say "привет"]
    "" [:noop]))
