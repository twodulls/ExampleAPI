package org.example.api.service;

import org.example.api.model.Tutorial;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class TutorialService {
    static List<Tutorial> tutorials = new ArrayList<Tutorial>();
    static int id = 0;

    public List<Tutorial> findAll() {
        return tutorials;
    }

    public List<Tutorial> findByTitleContaining(String title) {
        return tutorials.stream().filter(tutorial -> tutorial.getTitle().contains(title)).toList();
    }

    public Tutorial findById(int id) {
        return tutorials.stream().filter(tutorial -> id == tutorial.getId()).findAny().orElse(null);
    }

    public Tutorial save(Tutorial tutorial) {
        // update Tutorial
        if (tutorial.getId() != 0) {
            int _id = tutorial.getId();

            for (int idx = 0; idx < tutorials.size(); idx++)
                if (_id == tutorials.get(idx).getId()) {
                    tutorials.set(idx, tutorial);
                    break;
                }

            return tutorial;
        }

        // create new Tutorial
        tutorial.setId(++id);
        tutorials.add(tutorial);
        return tutorial;
    }

    public void deleteById(int id) {
        tutorials.removeIf(tutorial -> id == tutorial.getId());
    }

}
