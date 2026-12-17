(ns messenger.commands
  (:require [clojure.string :as str]))

(def help-text
  (str "команды: войти как <ник>; выйти; кто онлайн; создать комнату <комната>; "
       "зайти в комнату <комната>; выйти из комнаты; список комнат; кто в комнате; "
       "написать в <комната>: <текст>; лично <ник>: <текст>; покажи историю"))

(def ^:private rules
  [[#"(?iu)войти как (.+)"                  (fn [[_ nick]] [:login nick])]
   [#"(?iu)выйти"                           (fn [_] [:logout])]
   [#"(?iu)кто онлайн"                      (fn [_] [:online])]
   [#"(?iu)помощь"                          (fn [_] [:help])]
   [#"(?iu)создать комнату (.+)"            (fn [[_ room]] [:create-room room])]
   [#"(?iu)зайти в комнату (\S+)"           (fn [[_ room]] [:join-room room])]
   [#"(?iu)выйти из комнаты"                (fn [_] [:leave-room])]
   [#"(?iu)список комнат"                   (fn [_] [:rooms])]
   [#"(?iu)кто в комнате"                   (fn [_] [:who])]
   [#"(?iu)покажи историю"                  (fn [_] [:history])]
   [#"(?iu)написать в (\S+?)\s*:\s*(.+)"    (fn [[_ room text]] [:say-room room text])]
   [#"(?iu)лично (\S+?)\s*:\s*(.+)"         (fn [[_ nick text]] [:pm nick text])]])

(defn parse [line]
  (let [s (str/trim (str/replace (str line) #"\s+" " "))]
    (cond
      (str/blank? s) [:noop]
      :else (or (some (fn [[re f]] (some-> (re-matches re s) f)) rules)
                [:say s]))))
