(defproject text-interface "0.1.0-SNAPSHOT"
  :description "FIXME: write description"
  :url "https://example.com/FIXME"
  :license {:name "EPL-2.0 OR GPL-2.0-or-later WITH Classpath-exception-2.0"
            :url "https://www.eclipse.org/legal/epl-2.0/"}
  :plugins [[cider/cider-nrepl "0.42.1"]]
  :dependencies [[org.clojure/clojure "1.12.2"]
                 [org.clojure/data.json "2.5.2"]]
  :repl-options {:init-ns text-interface.core})
