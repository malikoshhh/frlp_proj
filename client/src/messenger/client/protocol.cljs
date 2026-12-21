(ns messenger.client.protocol
  (:require [clojure.string :as str]))

(defn- words [s]
  (if (str/blank? s) [] (str/split (str/trim s) #" ")))

(def ^:private rules
  [[#"MSG (\S+) (\S+?): (.*)" (fn [[_ room from text]] [:msg room from text])]
   [#"PM (\S+) (\S+?): (.*)"  (fn [[_ from to text]] [:pm from to text])]
   [#"HIST (\S+) (\S+?): (.*)" (fn [[_ room from text]] [:hist room from text])]
   [#"JOIN (\S+) (\S+)"       (fn [[_ room nick]] [:join room nick])]
   [#"LEAVE (\S+) (\S+)"      (fn [[_ room nick]] [:leave room nick])]
   [#"ONLINE ?(.*)"           (fn [[_ nicks]] [:online (words nicks)])]
   [#"ROOMS ?(.*)"            (fn [[_ rooms]] [:rooms (words rooms)])]
   [#"USERS (\S+) ?(.*)"      (fn [[_ room nicks]] [:users room (words nicks)])]
   [#"OK ?(.*)"               (fn [[_ text]] [:ok text])]
   [#"ERR ?(.*)"              (fn [[_ text]] [:err text])]])

(defn parse [line]
  (let [s (str/trimr (str line))]
    (or (some (fn [[re f]] (some-> (re-matches re s) f)) rules)
        [:unknown s])))
