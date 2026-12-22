# course watcher

tells you when a full class at brooklyn college opens up, so you don't have to keep refreshing the page.

![the app with some made up classes](screenshot.png)

it uses cuny's public class search, so you never have to log in. it won't sign you up for the class, you still do that part yourself on cunyfirst.

## how to use it

1. open the app
2. pick your major and search for your class (number, name or professor)
3. check the watch box

you get a pop-up when a seat opens. everything updates by itself every 5 minutes.

if you close the window while you're watching a class, it keeps running down by the clock. right click the icon to quit. there's also a box at the bottom to make it start when your computer turns on.

it saves the seat numbers for classes you're watching too. double click one in the watching tab to see a graph of how fast it filled up and how many times it opened back up.

## how to build it

you need java 21 and maven. run these in the project folder:

    mvn package
    java -jar target/course-watcher.jar

## how it works

- `CunyClassSearch` does the search on cuny's site
- `ResultsParser` pulls the classes and seat numbers out of the pages
- `Watcher` checks if anything opened since last time and sends the alert
- `WatchStore` saves your list and the seat history in a sqlite file
- `Semester` picks the right semester from the date
- `Startup` makes it start with windows
- `MainWindow` is the window you see, and `HistoryWindow` is the graph

the annoying part was the status icons. the alt text on cuny's page says "open" for every class, even the closed ones, so you have to read the title instead.

the other hard part was making it fast. each class has its own page for the seat numbers and they take about 2 seconds each, so it loads 4 at a time and only for classes you're watching or can see on the screen. that way it doesn't slow down cuny's site either.

## other stuff

- only works for undergrad classes right now
- your computer has to be on and awake, and the history only saves while the app is running
- it switches to the new semester by itself and drops classes from old ones
- made for windows, i haven't tried it on a mac
- this is a student project, cuny didn't make it and isn't part of it
