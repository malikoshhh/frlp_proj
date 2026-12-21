(ns messenger.client.protocol-test
  (:require [cljs.test :refer [deftest are]]
            [messenger.client.protocol :as protocol]))

(deftest parse-test
  (are [line event] (= event (protocol/parse line))
    "MSG книги Петя: привет" [:msg "книги" "Петя" "привет"]
    "MSG книги Петя: время: 12:00" [:msg "книги" "Петя" "время: 12:00"]
    "PM Вася Петя: как дела?" [:pm "Вася" "Петя" "как дела?"]
    "HIST книги Вася: старое" [:hist "книги" "Вася" "старое"]
    "JOIN книги Вася" [:join "книги" "Вася"]
    "LEAVE книги Вася" [:leave "книги" "Вася"]
    "ONLINE Вася Петя" [:online ["Вася" "Петя"]]
    "ONLINE" [:online []]
    "ROOMS книги кино" [:rooms ["книги" "кино"]]
    "ROOMS" [:rooms []]
    "USERS книги Вася Петя" [:users "книги" ["Вася" "Петя"]]
    "OK привет, Вася" [:ok "привет, Вася"]
    "ERR ник Вася уже занят" [:err "ник Вася уже занят"]
    "OK сообщений: 3\r" [:ok "сообщений: 3"]
    "что-то" [:unknown "что-то"]))
