(ns messenger.client.commands
  (:require [clojure.string :as str]))

(defn login [nick] (str "войти как " (str/trim nick)))
(def logout "выйти")
(def online "кто онлайн")
(def rooms "список комнат")
(def who "кто в комнате")
(def history "покажи историю")
(def leave-room "выйти из комнаты")
(defn create-room [room] (str "создать комнату " (str/trim room)))
(defn join-room [room] (str "зайти в комнату " room))
(defn say [room text] (str "написать в " room ": " text))
(defn pm [nick text] (str "лично " nick ": " text))

(def ^:private name-re (js/RegExp. "^[\\p{L}\\p{N}_-]{1,20}$" "u"))

(defn valid-name? [s]
  (boolean (re-matches name-re (str/trim (str s)))))
