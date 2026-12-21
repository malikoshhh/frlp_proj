(ns messenger.client.core
  (:require [reagent.dom.client :as rdc]))

(defonce root (delay (rdc/create-root (js/document.getElementById "app"))))

(defn app []
  [:div "мессенджер"])

(defn ^:dev/after-load mount []
  (rdc/render @root [app]))

(defn init []
  (mount))
