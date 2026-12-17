(ns messenger.protocol
  (:require [clojure.string :as str]))

(defn- words [& xs]
  (str/join " " (flatten xs)))

(defn reply-lines [[type & args]]
  (case type
    nil []
    :ok [(str "OK " (first args))]
    :err [(str "ERR " (first args))]
    :rooms [(words "ROOMS" args)]
    :online [(words "ONLINE" args)]
    :users [(words "USERS" args)]
    :hist (let [[room msgs] args]
            (conj (mapv #(str "HIST " room " " (:from %) ": " (:text %)) msgs)
                  (str "OK сообщений: " (count msgs))))))

(defn event-line [[type & args]]
  (case type
    :msg (let [[room nick text] args] (str "MSG " room " " nick ": " text))
    :pm (let [[from to text] args] (str "PM " from " " to ": " text))
    :join (words "JOIN" args)
    :leave (words "LEAVE" args)))
